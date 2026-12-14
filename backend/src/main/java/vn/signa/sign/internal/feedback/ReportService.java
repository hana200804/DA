package vn.signa.sign.internal.feedback;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.signa.audit.api.AuditEntityType;
import vn.signa.audit.api.AuditEntry;
import vn.signa.audit.api.AuditRecorder;
import vn.signa.catalog.api.SignCatalog;
import vn.signa.catalog.api.SignTypeView;
import vn.signa.identity.api.UserDirectory;
import vn.signa.shared.error.ApiException;
import vn.signa.shared.error.ErrorCode;
import vn.signa.shared.image.ImageFormat;
import vn.signa.shared.image.ImageValidation;
import vn.signa.shared.storage.Bucket;
import vn.signa.shared.storage.ObjectStorage;
import vn.signa.sign.clustering.SignStatus;
import vn.signa.sign.internal.feedback.ReportRepository.ReportRow;
import vn.signa.sign.internal.feedback.ReportRepository.SignRow;
import vn.signa.sign.internal.map.MapResult.LatLng;
import vn.signa.sign.internal.review.ReviewRequests.Edit;
import vn.signa.sign.internal.review.ReviewRequests.Reasoned;
import vn.signa.sign.internal.review.ReviewService;

@Service
public class ReportService {

  private static final Logger log = LoggerFactory.getLogger(ReportService.class);
  public static final int MAX_PHOTO_BYTES = 5 * 1024 * 1024;
  static final Duration PHOTO_RETENTION = Duration.ofDays(90);
  private static final Duration PHOTO_URL_TTL = Duration.ofMinutes(10);

  private final ReportRepository reports;
  private final ObjectStorage storage;
  private final UserDirectory users;
  private final SignCatalog catalog;
  private final ReviewService reviews;
  private final AuditRecorder audit;
  private final Clock clock;
  private final TransactionTemplate createTx;

  ReportService(
      ReportRepository reports,
      ObjectStorage storage,
      UserDirectory users,
      SignCatalog catalog,
      ReviewService reviews,
      AuditRecorder audit,
      Clock clock,
      PlatformTransactionManager transactionManager) {
    this.reports = reports;
    this.storage = storage;
    this.users = users;
    this.catalog = catalog;
    this.reviews = reviews;
    this.audit = audit;
    this.clock = clock;
    this.createTx = new TransactionTemplate(transactionManager);
    this.createTx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
  }

  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  public Receipt create(String signId, String userId, ReportMetadata metadata, byte[] photo) {
    ImageFormat format = photo == null ? null : validatePhoto(photo);
    if (!reports.isPublished(signId)) throw ApiException.notFound();
    if (reports.hasPending(signId, userId)) throw duplicateReport();

    String id = UUID.randomUUID().toString();
    String photoKey = format == null ? null : id + "." + format.extension();
    var discardPhoto = new AtomicBoolean(true);
    try {
      if (format != null)
        storage.put(Bucket.REPORT_PHOTOS, photoKey, photo, format.mediaType().toString());
      return createTx.execute(tx -> {
        TransactionSynchronizationManager.registerSynchronization(
            new TransactionSynchronization() {
              @Override
              public void afterCompletion(int status) {
                // Job dọn mồ côi đối chiếu MySQL nếu chưa xác định được kết quả commit.
                discardPhoto.set(status == STATUS_ROLLED_BACK);
              }
            });
        if (!reports.lockPublishedSign(signId)) throw ApiException.notFound();
        reports.insert(id, signId, userId, metadata, photoKey, now());
        return new Receipt(id, Status.PENDING);
      });
    } catch (DuplicateKeyException e) {
      throw duplicateReport();
    } finally {
      if (photoKey != null && discardPhoto.get()) deleteUncommittedPhoto(photoKey);
    }
  }

  private static ApiException duplicateReport() {
    return new ApiException(ErrorCode.CONFLICT, "Bạn đã có báo cáo đang chờ cho biển này");
  }

  static ImageFormat validatePhoto(byte[] photo) {
    if (photo.length > MAX_PHOTO_BYTES) throw new ApiException(ErrorCode.PAYLOAD_TOO_LARGE);
    return ImageValidation.validate(photo, 4096, 8_000_000L);
  }

  private void deleteUncommittedPhoto(String key) {
    try {
      storage.delete(Bucket.REPORT_PHOTOS, key);
    } catch (RuntimeException e) {
      log.warn("Không xoá được ảnh báo cáo {}", key, e);
    }
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public Page<Mine> mine(String userId, int page, int size) {
    Instant photoCutoff = now().minus(PHOTO_RETENTION);
    Map<String, String> names = new HashMap<>();
    List<Mine> items =
        reports.findMine(userId, page, size).stream()
            .map(row -> {
              String name =
                  names.computeIfAbsent(
                      row.code(),
                      code -> catalog.findType(code).map(SignTypeView::name).orElse(code));
              boolean visible =
                  row.status() == SignStatus.APPROVED || row.status() == SignStatus.UNDER_REVIEW;
              return Mine.from(
                  row.report(), row.code(), name, visible, photoUrl(row.report(), photoCutoff));
            })
            .toList();
    return new Page<>(items, page, size, reports.countMine(userId));
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public Page<Group> queue(Status status, Reason reason, int page, int size) {
    List<SignRow> signs = reports.findSigns(status, reason, page, size);
    long total = reports.countSigns(status, reason);
    if (signs.isEmpty()) return new Page<>(List.of(), page, size, total);

    var rows = reports.findForSigns(signs.stream().map(SignRow::id).toList(), status, reason);
    var names =
        users.displayNames(rows.stream().map(ReportRow::userId).collect(Collectors.toSet()));
    Instant photoCutoff = now().minus(PHOTO_RETENTION);
    var bySign =
        rows.stream()
            .collect(
                Collectors.groupingBy(
                    ReportRow::signId,
                    Collectors.mapping(
                        row -> toReport(row, names.get(row.userId()), photoCutoff),
                        Collectors.toList())));
    Map<String, String> signNames = new HashMap<>();
    List<Group> groups =
        signs.stream()
            .map(row -> {
              String name =
                  signNames.computeIfAbsent(
                      row.code(),
                      code -> catalog.findType(code).map(SignTypeView::name).orElse(code));
              var sign =
                  new Sign(row.id(), row.code(), name, row.location(), row.status(), row.version());
              return new Group(sign, bySign.getOrDefault(row.id(), List.of()));
            })
            .toList();
    return new Page<>(groups, page, size, total);
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public void accept(String id, String actorId, ReportAcceptance request) {
    var report = reports.lockPending(id).orElseThrow(ReportService::notPending);
    Resolution resolution =
        switch (request.action()) {
          case EDIT -> {
            var changes = request.changes();
            reviews.edit(
                actorId,
                report.signId(),
                new Edit(request.version(), changes.signTypeCode(), changes.location(), null));
            yield Resolution.EDITED;
          }
          case REMOVE -> {
            reviews.remove(
                actorId,
                report.signId(),
                new Reasoned(request.version(), "Chấp nhận báo cáo " + report.id()));
            yield Resolution.REMOVED;
          }
        };

    Instant now = now();
    if (!reports.accept(report.id(), actorId, resolution, now)) throw notPending();
    audit.record(
        AuditEntry.byUser(
            actorId,
            AuditEntityType.REPORT,
            report.id(),
            Status.ACCEPTED.name(),
            Map.of("status", Status.PENDING.name()),
            Map.of(
                "status",
                Status.ACCEPTED.name(),
                "resolution",
                resolution.name(),
                "resolvedBy",
                actorId,
                "resolvedAt",
                now),
            null));
  }

  @Transactional
  public void dismiss(String id, String actorId, String note) {
    Instant now = now();
    if (!reports.dismiss(id, actorId, note, now)) {
      throw notPending();
    }
    audit.record(
        AuditEntry.byUser(
            actorId,
            AuditEntityType.REPORT,
            id,
            Status.DISMISSED.name(),
            Map.of("status", Status.PENDING.name()),
            Map.of(
                "status",
                Status.DISMISSED.name(),
                "resolutionNote",
                note,
                "resolvedBy",
                actorId,
                "resolvedAt",
                now),
            note));
  }

  private static ApiException notPending() {
    return new ApiException(ErrorCode.CONFLICT, "Báo cáo không còn ở trạng thái đang chờ");
  }

  private String photoUrl(ReportRow row, Instant photoCutoff) {
    if (row.photoKey() != null
        && (row.resolvedAt() == null || row.resolvedAt().isAfter(photoCutoff))) {
      return storage.presignedGet(Bucket.REPORT_PHOTOS, row.photoKey(), PHOTO_URL_TTL);
    }
    return null;
  }

  private Report toReport(ReportRow row, String name, Instant photoCutoff) {
    return new Report(
        row.id(),
        row.reason(),
        row.description(),
        photoUrl(row, photoCutoff),
        name,
        row.createdAt(),
        row.status(),
        row.resolution(),
        row.resolutionNote());
  }

  private Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MILLIS);
  }

  public enum Reason {
    NOT_EXIST,
    WRONG_TYPE,
    WRONG_LOCATION,
    OTHER
  }

  public enum Status {
    PENDING,
    ACCEPTED,
    DISMISSED
  }

  public enum Resolution {
    EDITED,
    REMOVED
  }

  public record Page<T>(List<T> items, int page, int size, long total) {}

  public record Receipt(String id, Status status) {}

  public record Mine(
      String id,
      String signId,
      Reason reason,
      String description,
      Status status,
      Resolution resolution,
      String resolutionNote,
      Instant createdAt,
      Instant resolvedAt,
      String signTypeCode,
      String signName,
      boolean signVisible,
      String photoUrl) {
    private static Mine from(
        ReportRow row, String code, String name, boolean visible, String photoUrl) {
      return new Mine(
          row.id(),
          row.signId(),
          row.reason(),
          row.description(),
          row.status(),
          row.resolution(),
          row.resolutionNote(),
          row.createdAt(),
          row.resolvedAt(),
          code,
          name,
          visible,
          photoUrl);
    }
  }

  public record Sign(
      String id,
      String signTypeCode,
      String signName,
      LatLng location,
      SignStatus status,
      int version) {}

  public record Report(
      String id,
      Reason reason,
      String description,
      String photoUrl,
      String reporterName,
      Instant createdAt,
      Status status,
      Resolution resolution,
      String resolutionNote) {}

  public record Group(Sign sign, List<Report> reports) {}
}

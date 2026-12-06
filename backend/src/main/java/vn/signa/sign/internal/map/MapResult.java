package vn.signa.sign.internal.map;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import vn.signa.sign.api.SignSource;

/** Kết quả {@code GET /signs}: từng biển hoặc điểm gộp theo ô lưới. */
@Schema(oneOf = {MapResult.Signs.class, MapResult.Clusters.class})
public sealed interface MapResult {

  Mode mode();

  enum Mode {
    SIGNS,
    CLUSTERS
  }

  record LatLng(double lat, double lng) {}

  record MapSign(
      String id,
      String signTypeCode,
      String categoryCode,
      LatLng location,
      Integer headingDeg,
      String status,
      double confidence,
      SignSource source) {}

  record MapCluster(LatLng location, long count) {}

  record Signs(Mode mode, List<MapSign> items, boolean truncated) implements MapResult {
    public Signs(List<MapSign> items, boolean truncated) {
      this(Mode.SIGNS, List.copyOf(items), truncated);
    }
  }

  record Clusters(Mode mode, List<MapCluster> items) implements MapResult {
    public Clusters(List<MapCluster> items) {
      this(Mode.CLUSTERS, List.copyOf(items));
    }
  }
}

package vn.signa.recognition.internal;

import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

/** Hướng hiển thị EXIF trong APP1 của JPEG. Metadata thiếu hoặc sai được bỏ qua. */
final class JpegOrientation {
  static final int NORMAL = 1;
  private static final byte[] EXIF = {'E', 'x', 'i', 'f', 0, 0};

  private JpegOrientation() {}

  static int read(byte[] jpeg) {
    int offset = 2; // Sau marker SOI.
    while (offset < jpeg.length && jpeg[offset++] == (byte) 0xff) {
      while (offset < jpeg.length && jpeg[offset] == (byte) 0xff) offset++;
      if (offset >= jpeg.length) break;
      int marker = Byte.toUnsignedInt(jpeg[offset++]);
      if (marker == 0xda || marker == 0xd9 || marker == 0) break;
      if (marker == 1 || (marker >= 0xd0 && marker <= 0xd7)) continue;
      if (jpeg.length - offset < 2) break;
      int length = (Byte.toUnsignedInt(jpeg[offset]) << 8) | Byte.toUnsignedInt(jpeg[offset + 1]);
      if (length < 2 || length > jpeg.length - offset) break;
      int start = offset + 2;
      int end = offset + length;
      if (marker == 0xe1
          && end - start >= EXIF.length + 8
          && Arrays.equals(jpeg, start, start + EXIF.length, EXIF, 0, EXIF.length)) {
        return fromTiff(
            ByteBuffer.wrap(jpeg, start + EXIF.length, end - start - EXIF.length).slice());
      }
      offset = end;
    }
    return NORMAL;
  }

  private static int fromTiff(ByteBuffer tiff) {
    short byteOrder = tiff.getShort(0);
    if (byteOrder == 0x4949) tiff.order(ByteOrder.LITTLE_ENDIAN);
    else if (byteOrder != 0x4d4d) return NORMAL;
    if (tiff.getShort(2) != 42) return NORMAL;

    int ifd = tiff.getInt(4);
    if (ifd < 8 || ifd > tiff.limit() - 2) return NORMAL;
    int count = Short.toUnsignedInt(tiff.getShort(ifd));
    int first = ifd + 2;
    if (count > (tiff.limit() - first) / 12) return NORMAL;
    for (int i = 0; i < count; i++) {
      int entry = first + i * 12;
      if (tiff.getShort(entry) != 0x0112) continue;
      if (tiff.getShort(entry + 2) != 3 || tiff.getInt(entry + 4) != 1) return NORMAL;
      int orientation = tiff.getShort(entry + 8);
      return orientation >= 1 && orientation <= 8 ? orientation : NORMAL;
    }
    return NORMAL;
  }

  static boolean swapsAxes(int orientation) {
    return orientation >= 5;
  }

  static BufferedImage upright(BufferedImage image, int orientation) {
    int w = image.getWidth();
    int h = image.getHeight();
    AffineTransform transform =
        switch (orientation) {
          case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);
          case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);
          case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
          case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
          case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
          case 7 -> new AffineTransform(0, -1, -1, 0, h, w);
          case 8 -> new AffineTransform(0, -1, 1, 0, 0, w);
          default -> null;
        };
    if (transform == null) return image;
    boolean swap = swapsAxes(orientation);
    var upright = new BufferedImage(swap ? h : w, swap ? w : h, BufferedImage.TYPE_INT_RGB);
    var graphics = upright.createGraphics();
    try {
      graphics.drawImage(image, transform, null);
    } finally {
      graphics.dispose();
    }
    return upright;
  }
}

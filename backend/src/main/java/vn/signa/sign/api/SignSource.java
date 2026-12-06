package vn.signa.sign.api;

import io.swagger.v3.oas.annotations.media.Schema;

/** Nguồn dữ liệu của biển trên bản đồ. */
@Schema(description = "FIELD là nguồn thực địa; OSM_DEMO là biển minh hoạ suy từ OpenStreetMap.")
public enum SignSource {
  FIELD,
  OSM_DEMO
}

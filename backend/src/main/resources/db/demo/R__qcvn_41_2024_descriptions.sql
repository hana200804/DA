-- Chạy sau các repeatable nạp danh mục demo, kể cả ở schema cũ chưa có bộ đếm.
-- Mô tả mặc định đối chiếu QCVN 41:2024/BGTVT. Giữ nội dung quản trị viên đã sửa.
UPDATE sign_types AS t
JOIN (
  SELECT 'I.434a' AS code, 'Chỉ dẫn nơi xe buýt dừng, đỗ để đón và trả khách. Biển phụ có thể ghi thông tin tuyến và lộ trình.' AS old_description,
         'Chỉ dẫn nơi dừng, đỗ để hành khách lên xuống xe buýt. Biển phụ cung cấp thông tin tuyến. Nếu vị trí chỉ là điểm dừng, biển ghi Điểm dừng xe buýt.' AS description
  UNION ALL
  SELECT 'P.130' AS code, 'Cấm xe cơ giới dừng và đỗ ở phía đường có biển, trừ xe được quyền ưu tiên. Lệnh cấm bắt đầu tại biển và kéo dài đến nút giao kế tiếp hoặc vị trí kết thúc theo báo hiệu. Biển phụ có thể quy định thời gian áp dụng.' AS old_description,
         'Cấm xe cơ giới dừng và đỗ ở phía đường có biển, trừ xe được quyền ưu tiên. Xe buýt theo tuyến dừng ở vị trí được hướng dẫn. Lệnh cấm kéo dài từ biển đến nút giao tiếp giáp hoặc vị trí kết thúc theo báo hiệu. Biển phụ có thể quy định giờ áp dụng.' AS description
  UNION ALL
  SELECT 'R.415a' AS code, 'Cho biết số làn và loại xe được phép lưu thông trên từng làn. Khi cần chuyển làn để ra vào hoặc dừng, đỗ bên đường, thực hiện theo vạch kẻ và tổ chức giao thông tại chỗ.' AS old_description,
         'Cho biết số làn và loại xe được phép đi trên từng làn. Hiệu lệnh phân làn này không áp dụng khi xe chuyển làn để ra, vào hoặc dừng, đỗ bên đường. Khi chuyển làn, phải theo vạch kẻ và quy định tại chỗ.' AS description
  UNION ALL
  SELECT 'W.210' AS code, 'Báo trước chỗ đường bộ giao với đường sắt có rào chắn kín hoặc nửa kín và có nhân viên đường sắt điều khiển giao thông.' AS old_description,
         'Báo trước chỗ giao nhau giữa đường bộ và đường sắt có rào chắn, chẳng hạn cần chắn hoặc giàn chắn.' AS description
  UNION ALL
  SELECT 'W.239b' AS code, 'Cảnh báo vị trí có chiều cao tĩnh không bị giới hạn. Trị số thể hiện khoảng cách thực tế từ điểm cao nhất của mặt đường đến điểm thấp nhất của chướng ngại vật phía trên.' AS old_description,
         'Cảnh báo chướng ngại vật phía trên làm giới hạn khoảng trống theo chiều cao. Số trên biển chỉ khoảng cách thực tế từ điểm cao nhất của mặt đường đến điểm thấp nhất của chướng ngại vật.' AS description
) AS seed ON seed.code = t.code
SET t.description = seed.description, t.updated_at = UTC_TIMESTAMP(3)
WHERE t.label_map_version = 1 AND t.label_id IS NOT NULL
  AND (
    t.description IS NULL OR t.description = ''
    OR CAST(t.description AS BINARY) = CAST(seed.old_description AS BINARY)
  );

SET @catalog_update = IF(
  EXISTS (
    SELECT 1 FROM information_schema.tables
    WHERE table_schema = DATABASE() AND table_name = 'catalog_generation'
  ),
  'UPDATE catalog_generation SET generation = generation + 1 WHERE id = 1',
  'DO 0'
);
PREPARE update_demo_catalog_cache FROM @catalog_update;
EXECUTE update_demo_catalog_cache;
DEALLOCATE PREPARE update_demo_catalog_cache;

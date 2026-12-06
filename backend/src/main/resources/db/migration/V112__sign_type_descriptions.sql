-- Sinh từ ai/data/labels.yaml bằng ai/scripts/export_sign_catalog.py.
UPDATE sign_types AS t
JOIN (
  SELECT 'I.407a' AS code, 'Chỉ dẫn bắt đầu đoạn đường một chiều sau nút giao. Phương tiện đi theo chiều mũi tên và không quay đầu chạy ngược chiều, trừ xe được quyền ưu tiên.' AS description
  UNION ALL
SELECT 'I.409' AS code, 'Chỉ dẫn chỗ được phép quay đầu xe. Biển phụ S.502, nếu có, cho biết khoảng cách đến chỗ quay đầu.' AS description
  UNION ALL
SELECT 'I.423' AS code, 'Chỉ dẫn vị trí dành cho người đi bộ sang ngang. Người lái phải đi chậm, quan sát và nhường đường cho người đi bộ.' AS description
  UNION ALL
SELECT 'I.434a' AS code, 'Chỉ dẫn nơi xe buýt dừng, đỗ để đón và trả khách. Biển phụ có thể ghi thông tin tuyến và lộ trình.' AS description
  UNION ALL
SELECT 'other_indication' AS code, 'Các biển chỉ dẫn khác chưa tách thành lớp riêng trong mô hình. Thông tin chỉ dẫn tùy ký hiệu và nội dung của biển thực tế.' AS description
  UNION ALL
SELECT 'other_mandatory' AS code, 'Các biển hiệu lệnh khác chưa tách thành lớp riêng trong mô hình. Người tham gia giao thông làm theo hiệu lệnh của biển thực tế.' AS description
  UNION ALL
SELECT 'other_prohibitory' AS code, 'Các biển cấm hoặc hạn chế khác chưa tách thành lớp riêng trong mô hình. Hiệu lực cụ thể tùy biển thực tế và biển phụ đi kèm.' AS description
  UNION ALL
SELECT 'other_warning' AS code, 'Các biển nguy hiểm hoặc cảnh báo khác chưa tách thành lớp riêng trong mô hình. Nội dung cảnh báo tùy ký hiệu của biển thực tế.' AS description
  UNION ALL
SELECT 'P.102' AS code, 'Cấm xe cơ giới và xe thô sơ đi vào theo chiều đặt biển, trừ xe được quyền ưu tiên. Người đi bộ vẫn được đi trên vỉa hè hoặc lề đường.' AS description
  UNION ALL
SELECT 'P.103a' AS code, 'Cấm xe cơ giới đi vào, kể cả xe máy ba bánh có thùng. Xe máy hai bánh, xe gắn máy và xe được quyền ưu tiên được miễn lệnh cấm này.' AS description
  UNION ALL
SELECT 'P.103c' AS code, 'Cấm xe cơ giới rẽ trái, kể cả xe máy ba bánh có thùng. Xe máy hai bánh, xe gắn máy và xe được quyền ưu tiên được miễn lệnh cấm này.' AS description
  UNION ALL
SELECT 'P.104' AS code, 'Cấm xe máy đi vào, trừ xe được quyền ưu tiên. Người dắt xe máy vẫn được qua.' AS description
  UNION ALL
SELECT 'P.105' AS code, 'Cấm ô tô và các xe cơ giới khác, kể cả xe máy, đi qua đoạn đường có biển. Xe được quyền ưu tiên được miễn lệnh cấm này.' AS description
  UNION ALL
SELECT 'P.106a' AS code, 'Cấm ô tô tải, máy kéo và xe máy chuyên dùng đi vào đoạn đường có biển. Xe được quyền ưu tiên được miễn lệnh cấm này.' AS description
  UNION ALL
SELECT 'P.117' AS code, 'Cấm xe vượt quá chiều cao ghi trên biển đi qua, kể cả xe được quyền ưu tiên. Tính chiều cao từ mặt đường hoặc mặt cầu đến điểm cao nhất của xe hoặc hàng trên xe.' AS description
  UNION ALL
SELECT 'P.123a' AS code, 'Cấm xe cơ giới và xe thô sơ rẽ trái tại nút giao, trừ xe được quyền ưu tiên. Lệnh cấm chỉ áp dụng cho việc rẽ trái.' AS description
  UNION ALL
SELECT 'P.123b' AS code, 'Cấm xe cơ giới và xe thô sơ rẽ phải tại nút giao, trừ xe được quyền ưu tiên. Lệnh cấm chỉ áp dụng cho việc rẽ phải.' AS description
  UNION ALL
SELECT 'P.124a' AS code, 'Cấm xe cơ giới và xe thô sơ quay đầu theo kiểu chữ U theo chiều mũi tên, trừ xe được quyền ưu tiên. Xe vẫn có thể rẽ trái để vào đường khác nếu được phép.' AS description
  UNION ALL
SELECT 'P.124c' AS code, 'Cấm các loại xe rẽ trái và cấm quay đầu. Áp dụng tại nút giao, chỗ mở dải phân cách hoặc theo hướng chỉ trên biển phụ.' AS description
  UNION ALL
SELECT 'P.124d' AS code, 'Cấm các loại xe rẽ phải và cấm quay đầu. Áp dụng tại nút giao, chỗ mở dải phân cách hoặc theo hướng chỉ trên biển phụ.' AS description
  UNION ALL
SELECT 'P.127_40' AS code, 'Xe cơ giới được chạy tối đa 40 km/h trong phạm vi hiệu lực, trừ xe được quyền ưu tiên. Người lái vẫn phải chọn tốc độ an toàn theo điều kiện thực tế.' AS description
  UNION ALL
SELECT 'P.127_50' AS code, 'Xe cơ giới được chạy tối đa 50 km/h trong phạm vi hiệu lực, trừ xe được quyền ưu tiên. Người lái vẫn phải chọn tốc độ an toàn theo điều kiện thực tế.' AS description
  UNION ALL
SELECT 'P.127_60' AS code, 'Xe cơ giới được chạy tối đa 60 km/h trong phạm vi hiệu lực, trừ xe được quyền ưu tiên. Người lái vẫn phải chọn tốc độ an toàn theo điều kiện thực tế.' AS description
  UNION ALL
SELECT 'P.127_80' AS code, 'Xe cơ giới được chạy tối đa 80 km/h trong phạm vi hiệu lực, trừ xe được quyền ưu tiên. Người lái vẫn phải chọn tốc độ an toàn theo điều kiện thực tế.' AS description
  UNION ALL
SELECT 'P.130' AS code, 'Cấm xe cơ giới dừng và đỗ ở phía đường có biển, trừ xe được quyền ưu tiên. Lệnh cấm bắt đầu tại biển và kéo dài đến nút giao kế tiếp hoặc vị trí kết thúc theo báo hiệu. Biển phụ có thể quy định thời gian áp dụng.' AS description
  UNION ALL
SELECT 'P.131a' AS code, 'Cấm xe cơ giới đỗ ở phía đường có biển, trừ xe được quyền ưu tiên. Phạm vi kéo dài đến nút giao kế tiếp hoặc vị trí kết thúc theo báo hiệu. Biển phụ có thể quy định thời gian áp dụng.' AS description
  UNION ALL
SELECT 'P.135' AS code, 'Báo nhiều lệnh cấm cùng kết thúc tại vị trí đặt biển. Các lệnh có thể kết thúc gồm hạn chế cự ly tối thiểu giữa hai xe và các lệnh cấm đã đặt trước đó thuộc dãy P.125 đến P.131.' AS description
  UNION ALL
SELECT 'P.137' AS code, 'Cấm rẽ trái và cấm rẽ phải tại nút giao phía trước, trừ xe được quyền ưu tiên. Khi có biển phụ, áp dụng theo thời gian hoặc loại xe ghi trên đó.' AS description
  UNION ALL
SELECT 'R.302a' AS code, 'Bắt buộc xe cơ giới và xe thô sơ đi vòng về bên phải chướng ngại vật theo chiều mũi tên. Biển đặt trước chướng ngại vật.' AS description
  UNION ALL
SELECT 'R.303' AS code, 'Tại nút giao có đảo an toàn, xe chuyển hướng phải chạy vòng quanh đảo theo chiều mũi tên.' AS description
  UNION ALL
SELECT 'R.415a' AS code, 'Cho biết số làn và loại xe được phép lưu thông trên từng làn. Khi cần chuyển làn để ra vào hoặc dừng, đỗ bên đường, thực hiện theo vạch kẻ và tổ chức giao thông tại chỗ.' AS description
  UNION ALL
SELECT 'R.420' AS code, 'Báo bắt đầu phạm vi phải tuân theo quy định giao thông ở khu đông dân cư. Phạm vi kết thúc tại R.421, và tốc độ tối đa theo biển P.127 nếu có.' AS description
  UNION ALL
SELECT 'W.201a' AS code, 'Báo trước một chỗ ngoặt nguy hiểm vòng sang trái.' AS description
  UNION ALL
SELECT 'W.201b' AS code, 'Báo trước một chỗ ngoặt nguy hiểm vòng sang phải.' AS description
  UNION ALL
SELECT 'W.202' AS code, 'Báo trước các chỗ ngoặt ngược chiều nhau ở gần nhau, trong đó có ít nhất một chỗ ngoặt nguy hiểm. Hình trên biển cho biết hướng của chỗ ngoặt đầu tiên.' AS description
  UNION ALL
SELECT 'W.203a' AS code, 'Báo trước phần đường xe chạy đột ngột hẹp lại ở cả hai bên. Cần chú ý khi gặp xe ngược chiều và tuân theo biển phân quyền ưu tiên nếu có.' AS description
  UNION ALL
SELECT 'W.203c' AS code, 'Báo trước phần đường xe chạy đột ngột hẹp lại về phía phải. Cần chú ý khi gặp xe ngược chiều và tuân theo biển phân quyền ưu tiên nếu có.' AS description
  UNION ALL
SELECT 'W.205' AS code, 'Báo trước nút giao cùng mức giữa các tuyến đường cùng cấp. Các tuyến đường tại nút giao có cùng mức ưu tiên.' AS description
  UNION ALL
SELECT 'W.207' AS code, 'Báo trước nút giao với đường nhánh không ưu tiên. Xe trên đường có biển được ưu tiên qua nút giao và phải nhường xe được quyền ưu tiên theo quy định.' AS description
  UNION ALL
SELECT 'W.208' AS code, 'Báo trước nút giao với đường ưu tiên. Xe trên đường có biển phải nhường xe đi trên đường ưu tiên, trừ xe được quyền ưu tiên theo quy định.' AS description
  UNION ALL
SELECT 'W.210' AS code, 'Báo trước chỗ đường bộ giao với đường sắt có rào chắn kín hoặc nửa kín và có nhân viên đường sắt điều khiển giao thông.' AS description
  UNION ALL
SELECT 'W.220' AS code, 'Báo trước đoạn lên dốc nguy hiểm. Số trên biển chỉ độ dốc tính theo phần trăm và biển phụ S.501 cho biết chiều dài đoạn dốc.' AS description
  UNION ALL
SELECT 'W.224' AS code, 'Báo trước phần đường dành cho người đi bộ sang ngang. Người lái phải giảm tốc độ, nhường người đi bộ và chỉ đi tiếp khi an toàn cho họ.' AS description
  UNION ALL
SELECT 'W.225' AS code, 'Báo trước đoạn đường thường có trẻ em qua đường hoặc tụ tập. Cần đi chậm và đề phòng trẻ em bất ngờ đi vào phần đường xe chạy.' AS description
  UNION ALL
SELECT 'W.239b' AS code, 'Cảnh báo vị trí có chiều cao tĩnh không bị giới hạn. Trị số thể hiện khoảng cách thực tế từ điểm cao nhất của mặt đường đến điểm thấp nhất của chướng ngại vật phía trên.' AS description
  UNION ALL
SELECT 'W.245a' AS code, 'Nhắc người lái giảm tốc độ trước đoạn đường cần đi chậm.' AS description
) AS seed ON seed.code = t.code
SET t.description = seed.description, t.updated_at = UTC_TIMESTAMP(3)
WHERE t.label_map_version = 1 AND t.label_id IS NOT NULL
  AND (t.description IS NULL OR t.description = '');

UPDATE catalog_generation SET generation = generation + 1 WHERE id = 1 AND ROW_COUNT() > 0;

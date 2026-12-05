-- V112 điền mô tả nhưng lần chạy qua Flyway có thể giữ thế hệ cache cũ.
UPDATE catalog_generation SET generation = generation + 1 WHERE id = 1;

-- ============================================
-- 샘플 데이터 삽입 
-- ============================================

-- 1. 조선소 데이터
INSERT INTO shipyard (name, region, headquarters, established_date) VALUES
('한국조선해양', '거제', '중공업본부', '1972-03-10'),
('대우조선해양', '거제', '특수선본부', '1973-10-22');

-- 2. 선박 프로젝트 데이터
INSERT INTO ship_project (shipyard_id, project_name, ship_type, contract_date, expected_delivery_date, status) VALUES
(1, 'LNG-2024-001', 'LNG선', '2024-01-15', '2025-12-31', 'IN_PROGRESS'),
(2, 'CONTAINER-2024-002', '컨테이너선', '2024-03-01', '2025-10-15', 'IN_PROGRESS');

-- 3. 부품 데이터
INSERT INTO part (part_name, specification, unit, base_carbon_factor) VALUES
('엔진', 'MAN B&W 6S70ME-C', 'EA', 1250.50),
('강판', 'AH36 Grade Steel 20mm', 'TON', 2.15),
('LNG탱크', 'Membrane Type GTT', 'EA', 3500.00);

-- 4. 공급업체 데이터
INSERT INTO supplier (supplier_name, country, contact_person, phone, email, esg_rating) VALUES
('MAN Energy Solutions', 'Germany', 'Hans Mueller', '+49-821-322-0', 'contact@man-es.com', 'A'),
('POSCO', 'South Korea', '김철수', '+82-2-3457-0114', 'posco@posco.com', 'B'),
('Gaztransport & Technigaz', 'France', 'Pierre Dubois', '+33-1-40-90-50-00', 'contact@gtt.fr', 'A');

-- 5. 부품-공급업체 매핑
INSERT INTO part_supplier (part_id, supplier_id, unit_price, lead_time_days) VALUES
(1, 1, 1850000000, 180),  -- 엔진
(2, 2, 850000, 14),       -- 강판
(3, 3, 4500000000, 360);  -- LNG탱크

-- 6. 창고 데이터
INSERT INTO warehouse (warehouse_name, location, capacity) VALUES
('거제 중앙창고', '경남 거제시 장평동', 50000),
('거제 특수부품창고', '경남 거제시 고현동', 15000);

-- 7. 발주 데이터
INSERT INTO purchase_order (project_id, supplier_id, order_date, status, manager_name) VALUES
(1, 1, '2024-02-01', 'CONFIRMED', '김프로'),
(1, 2, '2024-02-15', 'CONFIRMED', '김프로');

-- 8. 발주 상세 데이터
INSERT INTO order_line (order_id, part_id, quantity, unit_price) VALUES
(1, 1, 1, 1850000000),    -- 엔진 1개
(2, 2, 1000, 850000);     -- 강판 1000톤

-- 9. 납품 데이터
INSERT INTO delivery (order_id, warehouse_id, delivery_date, expected_date, transport_method, transport_distance_km, status) VALUES
(1, 1, '2024-07-15', '2024-07-01', 'SHIP', 8500.0, 'INSPECTED'),
(2, 1, '2024-03-10', '2024-03-05', 'TRUCK', 35.0, 'INSPECTED');

-- 10. 납품 상세 데이터
INSERT INTO delivery_item (delivery_id, part_id, ordered_quantity, received_quantity, inspection_result, remarks) VALUES
(1, 1, 1, 1, 'PASS', '정상 입고'),
(2, 2, 1000, 1000, 'PASS', '정상 입고');

-- 11. 재고 데이터
INSERT INTO inventory (warehouse_id, part_id, quantity) VALUES
(1, 1, 1),      -- 엔진 1개
(1, 2, 1000);   -- 강판 1000톤

-- 12. 탄소 배출 기록
INSERT INTO carbon_emission_record (project_id, delivery_id, emission_type, co2e_amount, record_date, description) VALUES
(1, 1, 'TRANSPORT', 4250.50, '2024-07-15', '엔진 선박 운송 (독일->한국 8500km)'),
(1, 2, 'TRANSPORT', 12.30, '2024-03-10', '강판 트럭 운송 (포항->거제 35km)'),
(1, 1, 'PRODUCTION', 1250.50, '2024-07-01', '엔진 제조 배출');

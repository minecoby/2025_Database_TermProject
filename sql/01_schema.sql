-- 기존 테이블 삭제 
DROP TABLE IF EXISTS carbon_emission_record CASCADE;
DROP TABLE IF EXISTS delivery_item CASCADE;
DROP TABLE IF EXISTS delivery CASCADE;
DROP TABLE IF EXISTS order_line CASCADE;
DROP TABLE IF EXISTS purchase_order CASCADE;
DROP TABLE IF EXISTS inventory CASCADE;
DROP TABLE IF EXISTS warehouse CASCADE;
DROP TABLE IF EXISTS part_supplier CASCADE;
DROP TABLE IF EXISTS part CASCADE;
DROP TABLE IF EXISTS supplier CASCADE;
DROP TABLE IF EXISTS ship_project CASCADE;
DROP TABLE IF EXISTS shipyard CASCADE;

-- ============================================
-- 1. 조선소 (Shipyard)
-- ============================================
CREATE TABLE shipyard (
    shipyard_id SERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    region VARCHAR(50) NOT NULL,
    headquarters VARCHAR(100),
    established_date DATE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_shipyard_name UNIQUE (name)
);

-- ============================================
-- 2. 선박 프로젝트 (ShipProject)
-- ============================================
CREATE TABLE ship_project (
    project_id SERIAL PRIMARY KEY,
    shipyard_id INTEGER NOT NULL REFERENCES shipyard(shipyard_id) ON DELETE CASCADE,
    project_name VARCHAR(200) NOT NULL,
    ship_type VARCHAR(50) NOT NULL, -- LNG선, 컨테이너선, 유조선 등
    contract_date DATE NOT NULL,
    expected_delivery_date DATE,
    status VARCHAR(20) DEFAULT 'PLANNING', -- PLANNING, IN_PROGRESS, COMPLETED, DELAYED
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_project_status CHECK (status IN ('PLANNING', 'IN_PROGRESS', 'COMPLETED', 'DELAYED'))
);

-- ============================================
-- 3. 부품 (Part)
-- ============================================
CREATE TABLE part (
    part_id SERIAL PRIMARY KEY,
    part_name VARCHAR(100) NOT NULL,
    specification VARCHAR(200),
    unit VARCHAR(20) NOT NULL, -- EA, KG, M, L 등
    base_carbon_factor DECIMAL(10, 4) DEFAULT 0.0, -- 기본 탄소배출계수 
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_part_name_spec UNIQUE (part_name, specification)
);

-- ============================================
-- 4. 공급업체 (Supplier)
-- ============================================
CREATE TABLE supplier (
    supplier_id SERIAL PRIMARY KEY,
    supplier_name VARCHAR(100) NOT NULL,
    country VARCHAR(50) NOT NULL,
    contact_person VARCHAR(100),
    phone VARCHAR(50),
    email VARCHAR(100),
    esg_rating CHAR(1) DEFAULT 'C', -- A, B, C, D
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_esg_rating CHECK (esg_rating IN ('A', 'B', 'C', 'D')),
    CONSTRAINT uk_supplier_name UNIQUE (supplier_name)
);


-- ============================================
-- 5. 부품-공급업체 매핑 
-- ============================================
CREATE TABLE part_supplier (
    part_id INTEGER NOT NULL REFERENCES part(part_id) ON DELETE CASCADE,
    supplier_id INTEGER NOT NULL REFERENCES supplier(supplier_id) ON DELETE CASCADE,
    unit_price DECIMAL(12, 2) NOT NULL,
    lead_time_days INTEGER DEFAULT 7, 
    PRIMARY KEY (part_id, supplier_id)
);



-- ============================================
-- 6. 창고 (Warehouse)
-- ============================================
CREATE TABLE warehouse (
    warehouse_id SERIAL PRIMARY KEY,
    warehouse_name VARCHAR(100) NOT NULL,
    location VARCHAR(200) NOT NULL,
    capacity INTEGER, 
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- ============================================
-- 7. 재고 (Inventory)
-- ============================================
CREATE TABLE inventory (
    inventory_id SERIAL PRIMARY KEY,
    warehouse_id INTEGER NOT NULL REFERENCES warehouse(warehouse_id) ON DELETE CASCADE,
    part_id INTEGER NOT NULL REFERENCES part(part_id) ON DELETE CASCADE,
    quantity INTEGER DEFAULT 0 CHECK (quantity >= 0),
    last_updated TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_warehouse_part UNIQUE (warehouse_id, part_id)
);


-- ============================================
-- 8. 발주 (Purchase Order)
-- ============================================
CREATE TABLE purchase_order (
    order_id SERIAL PRIMARY KEY,
    project_id INTEGER NOT NULL REFERENCES ship_project(project_id) ON DELETE CASCADE,
    supplier_id INTEGER NOT NULL REFERENCES supplier(supplier_id) ON DELETE RESTRICT,
    order_date DATE NOT NULL DEFAULT CURRENT_DATE,
    status VARCHAR(20) DEFAULT 'PENDING', -- PENDING, CONFIRMED, CANCELLED
    manager_name VARCHAR(100),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_order_status CHECK (status IN ('PENDING', 'CONFIRMED', 'CANCELLED'))
);


-- ============================================
-- 9. 발주 상세 (Order Line)
-- ============================================
CREATE TABLE order_line (
    line_id SERIAL PRIMARY KEY,
    order_id INTEGER NOT NULL REFERENCES purchase_order(order_id) ON DELETE CASCADE,
    part_id INTEGER NOT NULL REFERENCES part(part_id) ON DELETE RESTRICT,
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    unit_price DECIMAL(12, 2) NOT NULL CHECK (unit_price >= 0),
    line_total DECIMAL(14, 2) GENERATED ALWAYS AS (quantity * unit_price) STORED
);


-- ============================================
-- 10. 납품 (Delivery)
-- ============================================
CREATE TABLE delivery (
    delivery_id SERIAL PRIMARY KEY,
    order_id INTEGER NOT NULL REFERENCES purchase_order(order_id) ON DELETE CASCADE,
    warehouse_id INTEGER NOT NULL REFERENCES warehouse(warehouse_id) ON DELETE RESTRICT,
    delivery_date DATE NOT NULL DEFAULT CURRENT_DATE,
    expected_date DATE, -- 예상 도착일
    transport_method VARCHAR(50), -- TRUCK, SHIP, AIR, RAIL
    transport_distance_km DECIMAL(10, 2), -- 운송 거리 
    status VARCHAR(20) DEFAULT 'IN_TRANSIT', -- IN_TRANSIT, ARRIVED, INSPECTED, REJECTED
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_delivery_status CHECK (status IN ('IN_TRANSIT', 'ARRIVED', 'INSPECTED', 'REJECTED'))
);


-- ============================================
-- 11. 납품 상세 (Delivery Item)
-- ============================================
CREATE TABLE delivery_item (
    delivery_item_id SERIAL PRIMARY KEY,
    delivery_id INTEGER NOT NULL REFERENCES delivery(delivery_id) ON DELETE CASCADE,
    part_id INTEGER NOT NULL REFERENCES part(part_id) ON DELETE RESTRICT,
    ordered_quantity INTEGER NOT NULL,
    received_quantity INTEGER NOT NULL CHECK (received_quantity >= 0),
    inspection_result VARCHAR(20) DEFAULT 'PENDING', -- PENDING, PASS, FAIL
    remarks TEXT,
    CONSTRAINT chk_inspection CHECK (inspection_result IN ('PENDING', 'PASS', 'FAIL'))
);


-- ============================================
-- 12. 탄소 배출 기록 (Carbon Emission Record)
-- ============================================
CREATE TABLE carbon_emission_record (
    emission_id SERIAL PRIMARY KEY,
    project_id INTEGER REFERENCES ship_project(project_id) ON DELETE CASCADE,
    delivery_id INTEGER REFERENCES delivery(delivery_id) ON DELETE CASCADE,
    emission_type VARCHAR(50) NOT NULL, -- TRANSPORT, STORAGE, PRODUCTION
    co2e_amount DECIMAL(12, 4) NOT NULL CHECK (co2e_amount >= 0), -- CO₂ equivalent (kg)
    record_date DATE NOT NULL DEFAULT CURRENT_DATE,
    description TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_emission_type CHECK (emission_type IN ('TRANSPORT', 'STORAGE', 'PRODUCTION', 'OTHER'))
);



-- ============================================
-- 인덱스 생성 
-- ============================================
CREATE INDEX idx_ship_project_shipyard ON ship_project(shipyard_id);
CREATE INDEX idx_ship_project_status ON ship_project(status);
CREATE INDEX idx_purchase_order_project ON purchase_order(project_id);
CREATE INDEX idx_purchase_order_supplier ON purchase_order(supplier_id);
CREATE INDEX idx_order_line_order ON order_line(order_id);
CREATE INDEX idx_delivery_order ON delivery(order_id);
CREATE INDEX idx_delivery_date ON delivery(delivery_date);
CREATE INDEX idx_carbon_project ON carbon_emission_record(project_id);
CREATE INDEX idx_carbon_delivery ON carbon_emission_record(delivery_id);
CREATE INDEX idx_carbon_type ON carbon_emission_record(emission_type);

package com.scm.service;

import com.scm.model.OrderItem;
import com.scm.util.DatabaseConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.util.List;

/**
 * [기능 2] 발주 및 재고 관리 트랜잭션 서비스
 *
 * 발주 등록 + 초기 납품 자동 생성 + 재고 반영을 하나의 트랜잭션으로 처리
 * 명시적 BEGIN/COMMIT/ROLLBACK을 사용하고, 교착 상태 발생 시 재시도
 */
public class OrderInventoryService {
    private static final Logger logger = LoggerFactory.getLogger(OrderInventoryService.class);
    private static final int MAX_RETRY_COUNT = 3; // Deadlock 재시도 횟수
    private static final String DEADLOCK_STATE = "40P01";

    public boolean createOrderWithDelivery(int projectId, int supplierId, List<OrderItem> orderItems,
                                          int warehouseId, String managerName) {
        logger.info("발주 및 재고 트랜잭션 시작: Project={}, Supplier={}, Items={}",
                   projectId, supplierId, orderItems.size());

        int retryCount = 0;
        while (retryCount < MAX_RETRY_COUNT) {
            try {
                boolean result = executeOrderTransaction(projectId, supplierId, orderItems,
                                                        warehouseId, managerName);
                if (result) {
                    logger.info("발주 및 재고 트랜잭션 성공 (재시도 횟수: {})", retryCount);
                }
                return result;
            } catch (SQLException e) {
                // Deadlock 발생 시 재시도
                if (DEADLOCK_STATE.equals(e.getSQLState())) {
                    retryCount++;
                    logger.warn("Deadlock 발생, 재시도 {}/{}", retryCount, MAX_RETRY_COUNT);
                    if (retryCount >= MAX_RETRY_COUNT) {
                        logger.error("Deadlock 재시도 횟수 초과", e);
                        System.out.println("\n[오류] 동시 접근으로 인한 교착 상태가 발생했습니다. 다시 시도해주세요.");
                        return false;
                    }
                    try {
                        Thread.sleep(100 * retryCount); // 재시도 전 대기
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                } else {
                    logger.error("발주 트랜잭션 중 오류 발생", e);
                    System.out.println("\n[오류] 발주 처리 중 오류가 발생했습니다: " + e.getMessage());
                    return false;
                }
            }
        }
        return false;
    }

    /**
     * 실제 트랜잭션 실행 로직
     */
    private boolean executeOrderTransaction(int projectId, int supplierId, List<OrderItem> orderItems,
                                           int warehouseId, String managerName) throws SQLException {
        Connection conn = null;
        PreparedStatement pstmt = null;
        ResultSet rs = null;

        try {
            conn = DatabaseConfig.getConnection();

            // ===== 트랜잭션 시작 =====
            conn.setAutoCommit(false);
            logger.debug("트랜잭션 시작 (AutoCommit=false)");

            // 1. Purchase Order 삽입
            String insertOrderSQL =
                "INSERT INTO purchase_order (project_id, supplier_id, order_date, status, manager_name) " +
                "VALUES (?, ?, CURRENT_DATE, 'CONFIRMED', ?) " +
                "RETURNING order_id";

            pstmt = conn.prepareStatement(insertOrderSQL);
            pstmt.setInt(1, projectId);
            pstmt.setInt(2, supplierId);
            pstmt.setString(3, managerName);

            rs = pstmt.executeQuery();
            if (!rs.next()) {
                throw new SQLException("발주서 생성 실패");
            }
            int orderId = rs.getInt("order_id");
            logger.debug("발주서 생성 완료: Order ID {}", orderId);

            DatabaseConfig.close(rs);
            DatabaseConfig.close(pstmt);

            // 2. Order Line 삽입 
            String insertLineSQL =
                "INSERT INTO order_line (order_id, part_id, quantity, unit_price) " +
                "VALUES (?, ?, ?, ?)";

            pstmt = conn.prepareStatement(insertLineSQL);

            for (OrderItem item : orderItems) {
                pstmt.setInt(1, orderId);
                pstmt.setInt(2, item.getPartId());
                pstmt.setInt(3, item.getQuantity());
                pstmt.setDouble(4, item.getUnitPrice());
                pstmt.addBatch();
                logger.debug("발주 라인 추가: {}", item);
            }

            int[] batchResults = pstmt.executeBatch();
            logger.debug("발주 라인 {}개 생성 완료", batchResults.length);

            DatabaseConfig.close(pstmt);

            // 3. Delivery 생성 
            String insertDeliverySQL =
                "INSERT INTO delivery (order_id, warehouse_id, delivery_date, expected_date, " +
                "                      transport_method, transport_distance_km, status) " +
                "VALUES (?, ?, CURRENT_DATE, CURRENT_DATE + INTERVAL '7 days', 'TRUCK', 50.0, 'INSPECTED') " +
                "RETURNING delivery_id";

            pstmt = conn.prepareStatement(insertDeliverySQL);
            pstmt.setInt(1, orderId);
            pstmt.setInt(2, warehouseId);

            rs = pstmt.executeQuery();
            if (!rs.next()) {
                throw new SQLException("납품 정보 생성 실패");
            }
            int deliveryId = rs.getInt("delivery_id");
            logger.debug("납품 정보 생성 완료: Delivery ID {}", deliveryId);

            DatabaseConfig.close(rs);
            DatabaseConfig.close(pstmt);

            // 4. Delivery Item 생성 
            String insertDeliveryItemSQL =
                "INSERT INTO delivery_item (delivery_id, part_id, ordered_quantity, received_quantity, inspection_result) " +
                "VALUES (?, ?, ?, ?, 'PASS')";

            pstmt = conn.prepareStatement(insertDeliveryItemSQL);

            int totalDeliveredQty = 0;
            for (OrderItem item : orderItems) {
                int deliveryQuantity = (int) Math.ceil(item.getQuantity() * 0.5);
                totalDeliveredQty += deliveryQuantity;

                pstmt.setInt(1, deliveryId);
                pstmt.setInt(2, item.getPartId());
                pstmt.setInt(3, deliveryQuantity);
                pstmt.setInt(4, deliveryQuantity);
                pstmt.addBatch();
                logger.debug("납품 상세 추가: 부품 {}, 수량 {} (50%)", item.getPartId(), deliveryQuantity);
            }

            pstmt.executeBatch();
            logger.debug("납품 상세 {}개 생성 완료", orderItems.size());

            DatabaseConfig.close(pstmt);

            // 5. 재고 반영 
            String upsertInventorySQL =
                "INSERT INTO inventory (warehouse_id, part_id, quantity, last_updated) " +
                "VALUES (?, ?, ?, CURRENT_TIMESTAMP) " +
                "ON CONFLICT (warehouse_id, part_id) " +
                "DO UPDATE SET quantity = inventory.quantity + EXCLUDED.quantity, " +
                "              last_updated = CURRENT_TIMESTAMP";

            pstmt = conn.prepareStatement(upsertInventorySQL);

            for (OrderItem item : orderItems) {
                int deliveryQuantity = (int) Math.ceil(item.getQuantity() * 0.5);
                pstmt.setInt(1, warehouseId);
                pstmt.setInt(2, item.getPartId());
                pstmt.setInt(3, deliveryQuantity);
                pstmt.addBatch();
                logger.debug("재고 반영 추가: Warehouse {}, Part {}, Qty {}", warehouseId, item.getPartId(), deliveryQuantity);
            }

            pstmt.executeBatch();
            logger.debug("재고 반영 완료");

            // ===== 트랜잭션 커밋 =====
            conn.commit();
            logger.info("트랜잭션 COMMIT 완료: Order ID {}", orderId);

            System.out.println("\n" + "=".repeat(80));
            System.out.println("  발주 및 재고 등록 성공");
            System.out.println("=".repeat(80));
            System.out.println("발주서 ID        : " + orderId);
            System.out.println("납품 ID          : " + deliveryId);
            System.out.println("발주 항목 수     : " + orderItems.size());
            System.out.println("총 납품 수량     : " + totalDeliveredQty + " (각 항목의 50%)");
            System.out.println("창고 ID          : " + warehouseId);
            System.out.println("-".repeat(80));
            System.out.println("[ 발주 항목 상세 ]");
            for (int i = 0; i < orderItems.size(); i++) {
                OrderItem item = orderItems.get(i);
                int deliveredQty = (int) Math.ceil(item.getQuantity() * 0.5);
                System.out.printf("%d. 부품ID=%d, 발주수량=%d, 납품수량=%d, 단가=%,.0f원\n",
                    i + 1, item.getPartId(), item.getQuantity(), deliveredQty, item.getUnitPrice());
            }
            System.out.println("=".repeat(80) + "\n");

            return true;

        } catch (SQLException e) {
            // 롤백 처리
            if (conn != null) {
                try {
                    conn.rollback();
                    logger.warn("트랜잭션 ROLLBACK 실행: {}", e.getMessage());
                } catch (SQLException rollbackEx) {
                    logger.error("ROLLBACK 실패", rollbackEx);
                }
            }
            throw e; 
        } finally {
            // AutoCommit 복원
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                } catch (SQLException e) {
                    logger.warn("AutoCommit 복원 실패", e);
                }
            }
            DatabaseConfig.close(rs);
            DatabaseConfig.close(pstmt);
            DatabaseConfig.close(conn);
        }
    }
}

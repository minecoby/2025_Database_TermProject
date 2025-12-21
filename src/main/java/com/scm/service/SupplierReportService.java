package com.scm.service;

import com.scm.util.DatabaseConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * [기능 3] 공급업체 ESG 및 지연 리포트 서비스
 *
 * 공급업체 정보, ESG 등급, 총 발주 금액, 지연 납품 비율을 조회
 */
public class SupplierReportService {
    private static final Logger logger = LoggerFactory.getLogger(SupplierReportService.class);

    /**
     * 공급업체 ESG 및 지연 리포트를 조회
     *
     * @param esgRatings       필터링할 ESG 등급 목록 (null이면 전체)
     * @param minDelayRate     최소 지연 비율 (0~100, null이면 필터 없음)
     * @param maxDelayRate     최대 지연 비율 (0~100, null이면 필터 없음)
     */
    public void showSupplierReport(List<String> esgRatings, Double minDelayRate, Double maxDelayRate) {
        logger.info("공급업체 ESG 리포트 조회 시작: ESG={}, DelayRate={}-{}",
                   esgRatings, minDelayRate, maxDelayRate);

        Connection conn = null;
        PreparedStatement pstmt = null;
        ResultSet rs = null;

        try {
            conn = DatabaseConfig.getConnection();

            // 공급업체별 발주 금액 및 지연 비율 조회
            StringBuilder query = new StringBuilder(
                "SELECT " +
                "    s.supplier_id, " +
                "    s.supplier_name, " +
                "    s.country, " +
                "    s.esg_rating, " +
                "    COALESCE(SUM(ol.line_total), 0) AS total_order_amount, " +
                "    COUNT(DISTINCT d.delivery_id) AS total_deliveries, " +
                "    COUNT(DISTINCT CASE WHEN d.delivery_date > d.expected_date THEN d.delivery_id END) AS delayed_deliveries, " +
                "    CASE " +
                "        WHEN COUNT(DISTINCT d.delivery_id) > 0 THEN " +
                "            (COUNT(DISTINCT CASE WHEN d.delivery_date > d.expected_date THEN d.delivery_id END)::DECIMAL / " +
                "             COUNT(DISTINCT d.delivery_id) * 100) " +
                "        ELSE 0 " +
                "    END AS delay_rate " +
                "FROM supplier s " +
                "LEFT JOIN purchase_order po ON s.supplier_id = po.supplier_id " +
                "LEFT JOIN order_line ol ON po.order_id = ol.order_id " +
                "LEFT JOIN delivery d ON po.order_id = d.order_id " +
                "WHERE 1=1 "
            );

            // ESG 등급 필터
            List<Object> params = new ArrayList<>();
            if (esgRatings != null && !esgRatings.isEmpty()) {
                query.append("AND s.esg_rating IN (");
                for (int i = 0; i < esgRatings.size(); i++) {
                    query.append(i > 0 ? ", ?" : "?");
                }
                query.append(") ");
                params.addAll(esgRatings);
            }

            query.append(
                "GROUP BY s.supplier_id, s.supplier_name, s.country, s.esg_rating " +
                "HAVING 1=1 "
            );

            // 지연 비율 필터
            if (minDelayRate != null) {
                query.append("AND (CASE WHEN COUNT(DISTINCT d.delivery_id) > 0 THEN " +
                           "(COUNT(DISTINCT CASE WHEN d.delivery_date > d.expected_date THEN d.delivery_id END)::DECIMAL / " +
                           "COUNT(DISTINCT d.delivery_id) * 100) ELSE 0 END) >= ? ");
                params.add(minDelayRate);
            }

            if (maxDelayRate != null) {
                query.append("AND (CASE WHEN COUNT(DISTINCT d.delivery_id) > 0 THEN " +
                           "(COUNT(DISTINCT CASE WHEN d.delivery_date > d.expected_date THEN d.delivery_id END)::DECIMAL / " +
                           "COUNT(DISTINCT d.delivery_id) * 100) ELSE 0 END) <= ? ");
                params.add(maxDelayRate);
            }

            query.append("ORDER BY total_order_amount DESC");

            pstmt = conn.prepareStatement(query.toString());

            for (int i = 0; i < params.size(); i++) {
                Object param = params.get(i);
                if (param instanceof String) {
                    pstmt.setString(i + 1, (String) param);
                } else if (param instanceof Double) {
                    pstmt.setDouble(i + 1, (Double) param);
                }
            }

            rs = pstmt.executeQuery();

            // 결과 출력
            System.out.println("\n" + "=".repeat(100));
            System.out.println("  공급업체 ESG 및 지연 리포트");
            System.out.println("=".repeat(100));
            System.out.printf("%-5s %-30s %-15s %-8s %15s %10s %10s %10s\n",
                "ID", "공급업체명", "국가", "ESG등급", "발주금액(원)", "총납품", "지연납품", "지연율(%)");
            System.out.println("-".repeat(100));

            boolean hasData = false;
            while (rs.next()) {
                hasData = true;
                int supplierId = rs.getInt("supplier_id");
                String supplierName = rs.getString("supplier_name");
                String country = rs.getString("country");
                String esgRating = rs.getString("esg_rating");
                long totalAmount = rs.getLong("total_order_amount");
                int totalDeliveries = rs.getInt("total_deliveries");
                int delayedDeliveries = rs.getInt("delayed_deliveries");
                double delayRate = rs.getDouble("delay_rate");

                System.out.printf("%-5d %-30s %-15s %-8s %,15d %10d %10d %9.2f%%\n",
                    supplierId, supplierName, country, esgRating, totalAmount,
                    totalDeliveries, delayedDeliveries, delayRate);
            }

            if (!hasData) {
                System.out.println("조회된 데이터가 없습니다.");
            }

            System.out.println("=".repeat(100) + "\n");

            logger.info("공급업체 ESG 리포트 조회 완료");

        } catch (SQLException e) {
            logger.error("공급업체 리포트 조회 중 오류 발생", e);
            System.out.println("\n[오류] 데이터베이스 조회 중 오류가 발생했습니다: " + e.getMessage());
        } finally {
            DatabaseConfig.close(rs);
            DatabaseConfig.close(pstmt);
            DatabaseConfig.close(conn);
        }
    }

    /**
     * 특정 공급업체의 최근 5개 발주서 요약 정보를 조회합니다.
     *
     * @param supplierId 공급업체 ID
     */
    public void showSupplierOrderDetails(int supplierId) {
        logger.info("공급업체 발주 상세 조회: Supplier ID {}", supplierId);

        Connection conn = null;
        PreparedStatement pstmt = null;
        ResultSet rs = null;

        try {
            conn = DatabaseConfig.getConnection();

            String query =
                "SELECT " +
                "    po.order_id, " +
                "    po.order_date, " +
                "    po.status, " +
                "    sp.project_name, " +
                "    SUM(ol.line_total) AS order_total, " +
                "    COUNT(DISTINCT d.delivery_id) AS total_deliveries, " +
                "    COUNT(DISTINCT CASE WHEN d.delivery_date > d.expected_date THEN d.delivery_id END) AS delayed_deliveries " +
                "FROM purchase_order po " +
                "JOIN ship_project sp ON po.project_id = sp.project_id " +
                "JOIN order_line ol ON po.order_id = ol.order_id " +
                "LEFT JOIN delivery d ON po.order_id = d.order_id " +
                "WHERE po.supplier_id = ? " +
                "GROUP BY po.order_id, po.order_date, po.status, sp.project_name " +
                "ORDER BY po.order_date DESC " +
                "LIMIT 5";

            pstmt = conn.prepareStatement(query);
            pstmt.setInt(1, supplierId);
            rs = pstmt.executeQuery();

            System.out.println("\n" + "=".repeat(110));
            System.out.println("  공급업체 최근 5개 발주서 상세");
            System.out.println("=".repeat(110));
            System.out.printf("%-10s %-15s %-15s %-30s %15s %10s %15s\n",
                "발주ID", "발주일", "상태", "프로젝트명", "발주금액(원)", "총납품", "지연납품");
            System.out.println("-".repeat(110));

            boolean hasData = false;
            while (rs.next()) {
                hasData = true;
                int totalDeliveries = rs.getInt("total_deliveries");
                int delayedDeliveries = rs.getInt("delayed_deliveries");
                String delayStatus = totalDeliveries > 0
                    ? delayedDeliveries + " (" + String.format("%.1f%%", (delayedDeliveries * 100.0 / totalDeliveries)) + ")"
                    : "0";

                System.out.printf("%-10d %-15s %-15s %-30s %,15d %10d %15s\n",
                    rs.getInt("order_id"),
                    rs.getDate("order_date"),
                    rs.getString("status"),
                    rs.getString("project_name"),
                    rs.getLong("order_total"),
                    totalDeliveries,
                    delayStatus
                );
            }

            if (!hasData) {
                System.out.println("해당 공급업체의 발주 내역이 없습니다.");
            }

            System.out.println("=".repeat(110) + "\n");

            logger.info("공급업체 발주 상세 조회 완료");

        } catch (SQLException e) {
            logger.error("공급업체 발주 상세 조회 중 오류 발생", e);
            System.out.println("\n[오류] 데이터베이스 조회 중 오류가 발생했습니다: " + e.getMessage());
        } finally {
            DatabaseConfig.close(rs);
            DatabaseConfig.close(pstmt);
            DatabaseConfig.close(conn);
        }
    }
}

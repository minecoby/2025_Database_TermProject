package com.scm.service;

import com.scm.util.DatabaseConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * [기능 1] 프로젝트 대시보드 및 리포트 서비스
 *
 * 프로젝트 기본 정보, 발주 금액, 공급업체 정보, 탄소 배출 데이터를 조회하고
 * 탄소 집약도 등의 지표를 계산하여 출력
 */
public class ProjectDashboardService {
    private static final Logger logger = LoggerFactory.getLogger(ProjectDashboardService.class);

    /**
     * 프로젝트 ID 또는 이름으로 대시보드 정보를 조회
     *
     * @param searchTerm 프로젝트 ID 또는 이름 
     */
    public void showProjectDashboard(String searchTerm) {
        logger.info("프로젝트 대시보드 조회 시작: {}", searchTerm);

        Connection conn = null;
        PreparedStatement pstmt = null;
        ResultSet rs = null;

        try {
            conn = DatabaseConfig.getConnection();

            // 1. 프로젝트 기본 정보 및 총 발주 금액 조회
            String projectQuery =
                "SELECT " +
                "    sp.project_id, " +
                "    sp.project_name, " +
                "    sp.ship_type, " +
                "    sp.contract_date, " +
                "    sp.expected_delivery_date, " +
                "    sp.status, " +
                "    sy.name AS shipyard_name, " +
                "    COALESCE(SUM(ol.line_total), 0) AS total_order_amount " +
                "FROM ship_project sp " +
                "LEFT JOIN shipyard sy ON sp.shipyard_id = sy.shipyard_id " +
                "LEFT JOIN purchase_order po ON sp.project_id = po.project_id " +
                "LEFT JOIN order_line ol ON po.order_id = ol.order_id " +
                "WHERE sp.project_id::TEXT LIKE ? OR sp.project_name LIKE ? " +
                "GROUP BY sp.project_id, sp.project_name, sp.ship_type, sp.contract_date, " +
                "         sp.expected_delivery_date, sp.status, sy.name";

            pstmt = conn.prepareStatement(projectQuery);
            String searchPattern = "%" + searchTerm + "%";
            pstmt.setString(1, searchPattern);
            pstmt.setString(2, searchPattern);

            rs = pstmt.executeQuery();

            if (!rs.next()) {
                System.out.println("\n[오류] 해당 프로젝트를 찾을 수 없습니다: " + searchTerm);
                logger.warn("프로젝트 조회 결과 없음: {}", searchTerm);
                return;
            }

            // 프로젝트 기본 정보 출력
            int projectId = rs.getInt("project_id");
            System.out.println("\n" + "=".repeat(80));
            System.out.println("  프로젝트 대시보드");
            System.out.println("=".repeat(80));
            System.out.println("프로젝트 ID       : " + projectId);
            System.out.println("프로젝트명        : " + rs.getString("project_name"));
            System.out.println("선종             : " + rs.getString("ship_type"));
            System.out.println("조선소           : " + rs.getString("shipyard_name"));
            System.out.println("계약일           : " + rs.getDate("contract_date"));
            System.out.println("예정 인도일      : " + rs.getDate("expected_delivery_date"));
            System.out.println("상태             : " + rs.getString("status"));
            System.out.printf("총 발주 금액     : %,d 원\n", rs.getLong("total_order_amount"));

            DatabaseConfig.close(rs);
            DatabaseConfig.close(pstmt);

            // 2. 상위 3개 공급업체별 발주 금액 조회
            String topSupplierQuery =
                "SELECT " +
                "    s.supplier_name, " +
                "    s.country, " +
                "    s.esg_rating, " +
                "    SUM(ol.line_total) AS supplier_total " +
                "FROM purchase_order po " +
                "JOIN supplier s ON po.supplier_id = s.supplier_id " +
                "JOIN order_line ol ON po.order_id = ol.order_id " +
                "WHERE po.project_id = ? " +
                "GROUP BY s.supplier_id, s.supplier_name, s.country, s.esg_rating " +
                "ORDER BY supplier_total DESC " +
                "LIMIT 3";

            pstmt = conn.prepareStatement(topSupplierQuery);
            pstmt.setInt(1, projectId);
            rs = pstmt.executeQuery();

            System.out.println("\n[ 상위 3개 공급업체별 발주 금액 ]");
            System.out.println("-".repeat(80));
            System.out.printf("%-30s %-15s %-10s %15s\n", "공급업체", "국가", "ESG등급", "발주금액(원)");
            System.out.println("-".repeat(80));

            while (rs.next()) {
                System.out.printf("%-30s %-15s %-10s %,15d\n",
                    rs.getString("supplier_name"),
                    rs.getString("country"),
                    rs.getString("esg_rating"),
                    rs.getLong("supplier_total")
                );
            }

            DatabaseConfig.close(rs);
            DatabaseConfig.close(pstmt);

            // 3. 탄소 배출 집계 
            String carbonQuery =
                "SELECT " +
                "    SUM(CASE WHEN emission_type = 'TRANSPORT' THEN co2e_amount ELSE 0 END) AS transport_emission, " +
                "    SUM(CASE WHEN emission_type = 'STORAGE' THEN co2e_amount ELSE 0 END) AS storage_emission, " +
                "    SUM(CASE WHEN emission_type = 'PRODUCTION' THEN co2e_amount ELSE 0 END) AS production_emission, " +
                "    SUM(co2e_amount) AS total_emission " +
                "FROM carbon_emission_record " +
                "WHERE project_id = ?";

            pstmt = conn.prepareStatement(carbonQuery);
            pstmt.setInt(1, projectId);
            rs = pstmt.executeQuery();

            System.out.println("\n[ 탄소 배출 현황 (kg CO₂e) ]");
            System.out.println("-".repeat(80));

            if (rs.next()) {
                double transportEmission = rs.getDouble("transport_emission");
                double storageEmission = rs.getDouble("storage_emission");
                double productionEmission = rs.getDouble("production_emission");
                double totalEmission = rs.getDouble("total_emission");

                System.out.printf("운송 배출        : %,.2f kg CO₂e\n", transportEmission);
                System.out.printf("보관 배출        : %,.2f kg CO₂e\n", storageEmission);
                System.out.printf("생산 배출        : %,.2f kg CO₂e\n", productionEmission);
                System.out.printf("총 배출량        : %,.2f kg CO₂e\n", totalEmission);

                // 4. 탄소 집약도 계산 
                DatabaseConfig.close(rs);
                DatabaseConfig.close(pstmt);

                String amountQuery = "SELECT COALESCE(SUM(ol.line_total), 0) AS total_amount " +
                                   "FROM purchase_order po " +
                                   "JOIN order_line ol ON po.order_id = ol.order_id " +
                                   "WHERE po.project_id = ?";
                pstmt = conn.prepareStatement(amountQuery);
                pstmt.setInt(1, projectId);
                rs = pstmt.executeQuery();

                if (rs.next()) {
                    long totalAmount = rs.getLong("total_amount");
                    if (totalAmount > 0) {
                        double carbonIntensity = (totalEmission * 1000000) / totalAmount; 
                        System.out.println("\n[ 탄소 집약도 ]");
                        System.out.printf("탄소 집약도      : %.4f kg CO₂e / 백만원\n", carbonIntensity);
                        System.out.println("(총 탄소 배출량 / 총 발주 금액)");
                    }
                }
            }

            System.out.println("=".repeat(80) + "\n");
            logger.info("프로젝트 대시보드 조회 완료: Project ID {}", projectId);

        } catch (SQLException e) {
            logger.error("프로젝트 대시보드 조회 중 오류 발생", e);
            System.out.println("\n[오류] 데이터베이스 조회 중 오류가 발생했습니다: " + e.getMessage());
        } finally {
            DatabaseConfig.close(rs);
            DatabaseConfig.close(pstmt);
            DatabaseConfig.close(conn);
        }
    }
}

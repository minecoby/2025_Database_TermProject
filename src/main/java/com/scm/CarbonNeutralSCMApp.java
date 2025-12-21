package com.scm;

import com.scm.model.OrderItem;
import com.scm.service.OrderInventoryService;
import com.scm.service.ProjectDashboardService;
import com.scm.service.SupplierReportService;
import com.scm.util.DatabaseConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

/**
 * 탄소중립 스마트 SCM 플랫폼 메인 애플리케이션
 *
 * 1. 프로젝트 대시보드 및 리포트
 * 2. 발주 및 재고 관리
 * 3. 공급업체 ESG 및 지연 리포트
 * 4. 예외 처리 및 로깅
 */
public class CarbonNeutralSCMApp {
    private static final Logger logger = LoggerFactory.getLogger(CarbonNeutralSCMApp.class);

    private final Scanner scanner;
    private final ProjectDashboardService dashboardService;
    private final OrderInventoryService orderService;
    private final SupplierReportService supplierService;

    public CarbonNeutralSCMApp() {
        this.scanner = new Scanner(System.in);
        this.dashboardService = new ProjectDashboardService();
        this.orderService = new OrderInventoryService();
        this.supplierService = new SupplierReportService();
    }

    public static void main(String[] args) {
        logger.info("==================== 애플리케이션 시작 ====================");
        System.out.println("\n" + "=".repeat(80));
        System.out.println("  탄소중립 스마트 SCM 플랫폼");
        System.out.println("  Carbon Neutral Supply Chain Management Platform");
        System.out.println("=".repeat(80) + "\n");

        // DB 연결 테스트
        System.out.println("[시스템] 데이터베이스 연결 확인 중...");
        if (!DatabaseConfig.testConnection()) {
            System.err.println("[오류] 데이터베이스에 연결할 수 없습니다. 설정을 확인해주세요.");
            logger.error("데이터베이스 연결 실패 - 애플리케이션 종료");
            return;
        }
        System.out.println("[성공] 데이터베이스 연결 완료\n");

        // 메인 애플리케이션 실행
        CarbonNeutralSCMApp app = new CarbonNeutralSCMApp();
        app.run();

        logger.info("==================== 애플리케이션 종료 ====================");
    }

    public void run() {
        try {
            boolean running = true;
            while (running) {
                displayMainMenu();
                String choice = scanner.nextLine().trim();

                try {
                    switch (choice) {
                        case "1":
                            handleProjectDashboard();
                            break;
                        case "2":
                            handleCreateOrder();
                            break;
                        case "3":
                            handleSupplierReport();
                            break;
                        case "4":
                            handleSupplierDetails();
                            break;
                        case "0":
                            running = false;
                            System.out.println("\n프로그램을 종료합니다. 감사합니다!");
                            logger.info("사용자 종료 요청");
                            break;
                        default:
                            System.out.println("\n[경고] 잘못된 선택입니다. 다시 시도해주세요.\n");
                    }
                } catch (Exception e) {
                    logger.error("메뉴 처리 중 예외 발생", e);
                    System.out.println("\n[오류] 처리 중 오류가 발생했습니다: " + e.getMessage());
                    System.out.println("계속 진행하려면 Enter를 누르세요...");
                    scanner.nextLine();
                }
            }
        } finally {
            scanner.close();
        }
    }

    private void displayMainMenu() {
        System.out.println("\n" + "=".repeat(80));
        System.out.println("  [ 메인 메뉴 ]");
        System.out.println("=".repeat(80));
        System.out.println("  1. 프로젝트 대시보드 조회");
        System.out.println("  2. 발주 및 재고 등록 (트랜잭션)");
        System.out.println("  3. 공급업체 ESG 및 지연 리포트");
        System.out.println("  4. 공급업체 발주 상세 조회");
        System.out.println("  0. 종료");
        System.out.println("=".repeat(80));
        System.out.print("선택 >> ");
    }

    /**
     * [기능 1] 프로젝트 대시보드 조회
     */
    private void handleProjectDashboard() {
        System.out.println("\n" + "-".repeat(80));
        System.out.println("  [ 프로젝트 대시보드 조회 ]");
        System.out.println("-".repeat(80));
        System.out.print("프로젝트 ID 또는 프로젝트명 (부분 검색 가능) >> ");
        String searchTerm = scanner.nextLine().trim();

        if (searchTerm.isEmpty()) {
            System.out.println("[경고] 검색어를 입력해주세요.");
            return;
        }

        dashboardService.showProjectDashboard(searchTerm);
        pauseForUser();
    }

    /**
     * [기능 2] 발주 및 재고 등록 
     */
    private void handleCreateOrder() {
        System.out.println("\n" + "-".repeat(80));
        System.out.println("  [ 발주 및 재고 등록 ]");
        System.out.println("-".repeat(80));

        try {
            System.out.print("프로젝트 ID >> ");
            int projectId = Integer.parseInt(scanner.nextLine().trim());

            System.out.print("공급업체 ID >> ");
            int supplierId = Integer.parseInt(scanner.nextLine().trim());

            System.out.print("담당자명 >> ");
            String managerName = scanner.nextLine().trim();

            System.out.print("입고 창고 ID >> ");
            int warehouseId = Integer.parseInt(scanner.nextLine().trim());

            // 발주 항목 입력
            List<OrderItem> orderItems = new ArrayList<>();
            System.out.println("\n[ 발주 항목 입력 ]");
            System.out.println("발주할 부품 정보를 입력하세요. (입력 종료는 부품 ID에 0 입력)");

            while (true) {
                System.out.print("\n부품 ID (종료: 0) >> ");
                int partId = Integer.parseInt(scanner.nextLine().trim());

                if (partId == 0) {
                    break;
                }

                System.out.print("발주 수량 >> ");
                int quantity = Integer.parseInt(scanner.nextLine().trim());

                System.out.print("단가 (원) >> ");
                double unitPrice = Double.parseDouble(scanner.nextLine().trim());

                // 입력 값 검증
                if (quantity <= 0 || unitPrice < 0) {
                    System.out.println("[경고] 수량과 단가는 올바른 값을 입력해주세요. 이 항목은 무시됩니다.");
                    continue;
                }

                orderItems.add(new OrderItem(partId, quantity, unitPrice));
                System.out.println("[확인] 항목 추가됨: 부품 " + partId + ", 수량 " + quantity + ", 단가 " + String.format("%,.0f", unitPrice) + "원");
            }

            if (orderItems.isEmpty()) {
                System.out.println("\n[경고] 발주 항목이 없습니다. 발주를 취소합니다.");
                return;
            }

            // 입력 확인
            System.out.println("\n[ 발주 요약 ]");
            System.out.println("프로젝트 ID  : " + projectId);
            System.out.println("공급업체 ID  : " + supplierId);
            System.out.println("담당자명     : " + managerName);
            System.out.println("창고 ID      : " + warehouseId);
            System.out.println("발주 항목 수 : " + orderItems.size());
            System.out.print("\n발주를 진행하시겠습니까? (y/n) >> ");
            String confirm = scanner.nextLine().trim().toLowerCase();

            if (!confirm.equals("y")) {
                System.out.println("발주가 취소되었습니다.");
                return;
            }

            // 트랜잭션 실행
            boolean success = orderService.createOrderWithDelivery(
                projectId, supplierId, orderItems, warehouseId, managerName
            );

            if (!success) {
                System.out.println("\n[실패] 발주 등록에 실패했습니다.");
            }

        } catch (NumberFormatException e) {
            System.out.println("\n[오류] 숫자 형식이 올바르지 않습니다.");
            logger.warn("발주 등록 - 숫자 형식 오류", e);
        }

        pauseForUser();
    }

    /**
     * [기능 3] 공급업체 ESG 및 지연 리포트
     */
    private void handleSupplierReport() {
        System.out.println("\n" + "-".repeat(80));
        System.out.println("  [ 공급업체 ESG 및 지연 리포트 ]");
        System.out.println("-".repeat(80));

        // ESG 등급 필터
        System.out.print("ESG 등급 필터 (A,B,C,D - 쉼표로 구분, 전체는 Enter) >> ");
        String esgInput = scanner.nextLine().trim();
        List<String> esgRatings = null;
        if (!esgInput.isEmpty()) {
            esgRatings = Arrays.asList(esgInput.split(","));
            for (int i = 0; i < esgRatings.size(); i++) {
                esgRatings.set(i, esgRatings.get(i).trim().toUpperCase());
            }
        }

        // 지연 비율 필터
        Double minDelayRate = null;
        Double maxDelayRate = null;

        System.out.print("최소 지연율 (%, 필터 없으면 Enter) >> ");
        String minInput = scanner.nextLine().trim();
        if (!minInput.isEmpty()) {
            try {
                minDelayRate = Double.parseDouble(minInput);
            } catch (NumberFormatException e) {
                System.out.println("[경고] 올바른 숫자를 입력해주세요.");
            }
        }

        System.out.print("최대 지연율 (%, 필터 없으면 Enter) >> ");
        String maxInput = scanner.nextLine().trim();
        if (!maxInput.isEmpty()) {
            try {
                maxDelayRate = Double.parseDouble(maxInput);
            } catch (NumberFormatException e) {
                System.out.println("[경고] 올바른 숫자를 입력해주세요.");
            }
        }

        supplierService.showSupplierReport(esgRatings, minDelayRate, maxDelayRate);
        pauseForUser();
    }

    /**
     * [기능 3-2] 공급업체 발주 상세 조회
     */
    private void handleSupplierDetails() {
        System.out.println("\n" + "-".repeat(80));
        System.out.println("  [ 공급업체 발주 상세 조회 ]");
        System.out.println("-".repeat(80));
        System.out.print("공급업체 ID >> ");

        try {
            int supplierId = Integer.parseInt(scanner.nextLine().trim());
            supplierService.showSupplierOrderDetails(supplierId);
        } catch (NumberFormatException e) {
            System.out.println("\n[오류] 올바른 숫자를 입력해주세요.");
            logger.warn("공급업체 상세 조회 - 숫자 형식 오류", e);
        }

        pauseForUser();
    }

    /**
     * 사용자 입력 대기
     */
    private void pauseForUser() {
        System.out.println("\n계속하려면 Enter를 누르세요...");
        scanner.nextLine();
    }
}

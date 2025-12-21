package com.scm.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * 데이터베이스 연결 설정 관리 클래스
 * 환경 설정 파일(database.properties)에서 DB 접속 정보를 로드하고
 * Connection 객체를 생성/관리
 */
public class DatabaseConfig {
    private static final Logger logger = LoggerFactory.getLogger(DatabaseConfig.class);

    private static String url;
    private static String username;
    private static String password;
    private static String driver;

    static {
        loadConfig();
    }

    /**
     * 설정 파일에서 DB 접속 정보를 로드
     */
    private static void loadConfig() {
        Properties props = new Properties();
        String configPath = "config/database.properties";

        try (FileInputStream fis = new FileInputStream(configPath)) {
            props.load(fis);

            url = props.getProperty("db.url");
            username = props.getProperty("db.username");
            password = props.getProperty("db.password");
            driver = props.getProperty("db.driver", "org.postgresql.Driver");

            // JDBC 드라이버 로드
            Class.forName(driver);

            logger.info("데이터베이스 설정 로드 완료: {}", url);
        } catch (IOException e) {
            logger.error("설정 파일 로드 실패: {}", configPath, e);
            throw new RuntimeException("데이터베이스 설정 파일을 찾을 수 없습니다: " + configPath, e);
        } catch (ClassNotFoundException e) {
            logger.error("JDBC 드라이버 로드 실패: {}", driver, e);
            throw new RuntimeException("JDBC 드라이버를 찾을 수 없습니다: " + driver, e);
        }
    }

    /**
     * 데이터베이스 연결을 생성
     *
     */
    public static Connection getConnection() throws SQLException {
        try {
            Connection conn = DriverManager.getConnection(url, username, password);
            logger.debug("데이터베이스 연결 성공");
            return conn;
        } catch (SQLException e) {
            logger.error("데이터베이스 연결 실패", e);
            throw e;
        }
    }

    /**
     * 연결 테스트를 수행
     *
     * @return 연결 성공 여부
     */
    public static boolean testConnection() {
        try (Connection conn = getConnection()) {
            logger.info("데이터베이스 연결 테스트 성공: {}", url);
            return true;
        } catch (SQLException e) {
            logger.error("데이터베이스 연결 테스트 실패", e);
            return false;
        }
    }

    public static void close(AutoCloseable autoCloseable) {
        if (autoCloseable != null) {
            try {
                autoCloseable.close();
            } catch (Exception e) {
                logger.warn("리소스 종료 중 오류 발생", e);
            }
        }
    }
}

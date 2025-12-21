package com.scm.model;

/**
 * 발주 항목 데이터 클래스
 * 부품ID, 수량, 단가를 담는 데이터 객체
 */
public class OrderItem {
    private int partId;
    private int quantity;
    private double unitPrice;

    public OrderItem(int partId, int quantity, double unitPrice) {
        this.partId = partId;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
    }

    public int getPartId() {
        return partId;
    }

    public int getQuantity() {
        return quantity;
    }

    public double getUnitPrice() {
        return unitPrice;
    }

    @Override
    public String toString() {
        return String.format("부품ID=%d, 수량=%d, 단가=%.2f", partId, quantity, unitPrice);
    }
}

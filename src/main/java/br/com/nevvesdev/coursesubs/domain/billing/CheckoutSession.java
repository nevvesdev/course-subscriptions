package br.com.nevvesdev.coursesubs.domain.billing;

public record CheckoutSession(String id, String url, Status status) {

    public enum Status { OPEN, COMPLETE, EXPIRED }
}
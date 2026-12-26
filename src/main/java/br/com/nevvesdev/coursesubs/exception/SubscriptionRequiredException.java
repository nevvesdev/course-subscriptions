package br.com.nevvesdev.coursesubs.exception;

public class SubscriptionRequiredException extends RuntimeException {

    public SubscriptionRequiredException() {
        super("É necessário ter uma assinatura ativa.");
    }
}
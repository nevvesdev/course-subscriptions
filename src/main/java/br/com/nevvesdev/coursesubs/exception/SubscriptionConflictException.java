package br.com.nevvesdev.coursesubs.exception;

public class SubscriptionConflictException extends RuntimeException {

    public SubscriptionConflictException(String mensagem) {
        super(mensagem);
    }
}
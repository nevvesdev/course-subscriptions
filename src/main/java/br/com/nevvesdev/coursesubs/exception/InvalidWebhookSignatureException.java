package br.com.nevvesdev.coursesubs.exception;

public class InvalidWebhookSignatureException extends RuntimeException {

    public InvalidWebhookSignatureException() {
        super("Assinatura do webhook inválida.");
    }
}
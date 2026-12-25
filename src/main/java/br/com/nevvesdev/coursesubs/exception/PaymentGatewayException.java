package br.com.nevvesdev.coursesubs.exception;

public class PaymentGatewayException extends RuntimeException {

    public PaymentGatewayException(Throwable causa) {
        super("Não foi possível falar com o provedor de pagamentos. Tente novamente.", causa);
    }
}
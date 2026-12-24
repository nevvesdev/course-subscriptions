package br.com.nevvesdev.coursesubs.domain.identity;

public interface TokenIssuer {

    AccessToken emitir(User user);
}
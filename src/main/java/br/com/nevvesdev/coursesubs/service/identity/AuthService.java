package br.com.nevvesdev.coursesubs.service.identity;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import br.com.nevvesdev.coursesubs.domain.identity.AccessToken;
import br.com.nevvesdev.coursesubs.domain.identity.TokenIssuer;
import br.com.nevvesdev.coursesubs.domain.identity.User;
import br.com.nevvesdev.coursesubs.domain.identity.UserRepository;
import br.com.nevvesdev.coursesubs.exception.EmailAlreadyUsedException;
import br.com.nevvesdev.coursesubs.exception.InvalidCredentialsException;
import br.com.nevvesdev.coursesubs.exception.ResourceNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenIssuer tokenIssuer;
    private final String hashFicticio;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       TokenIssuer tokenIssuer) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenIssuer = tokenIssuer;
        this.hashFicticio = passwordEncoder.encode("senha-que-nao-pertence-a-ninguem");
    }

    public User cadastrar(String nome, String email, String senha) {
        User user = new User(nome.trim(), normalizar(email), passwordEncoder.encode(senha));
        try {
            // A restrição UNIQUE é a garantia real, inclusive com requisições simultâneas.
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new EmailAlreadyUsedException();
        }
    }

    public AccessToken autenticar(String email, String senha) {
        Optional<User> user = userRepository.findByEmail(normalizar(email));
        // Compara sempre um hash, para o tempo de resposta não revelar se o e-mail existe.
        String hash = user.map(User::getPasswordHash).orElse(hashFicticio);
        boolean senhaConfere = passwordEncoder.matches(senha, hash);

        if (user.isEmpty() || !senhaConfere) {
            throw new InvalidCredentialsException();
        }
        return tokenIssuer.emitir(user.get());
    }

    public User buscarPorId(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
    }

    private static String normalizar(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
package back.service;

import back.dto.UserResponse;
import back.exception.DuplicateUserException;
import back.exception.InvalidRegistrationException;
import back.model.LoginModel;
import back.model.RegistroModel;
import back.repository.UsuarioRepository;
import back.security.JwtService;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {

        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public UserResponse register(RegistroModel registro) {
        String email = registro.getEmail().strip().toLowerCase(Locale.ROOT);
        String nickname = registro.getNickname().strip().toLowerCase(Locale.ROOT);

        if (registro.getSenha().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidRegistrationException("A senha excede o limite suportado.");
        }
        if (usuarioRepository.existsByEmailIgnoreCase(email)
                || usuarioRepository.existsByNicknameIgnoreCase(nickname)) {
            throw new DuplicateUserException();
        }

        registro.setNome(registro.getNome().strip());
        registro.setEmail(email);
        registro.setNickname(nickname);
        registro.setSenha(passwordEncoder.encode(registro.getSenha()));

        return UserResponse.from(usuarioRepository.save(registro));
    }

    @Transactional(readOnly = true)
    public String login(LoginModel loginModel) {
        RegistroModel usuario = usuarioRepository
                .findByEmailIgnoreCase(loginModel.getEmail().strip())
                .orElseThrow(() -> new BadCredentialsException("Credenciais inválidas."));

        if (loginModel.getPassword().getBytes(StandardCharsets.UTF_8).length > 72
                || !passwordEncoder.matches(loginModel.getPassword(), usuario.getSenha())) {
            throw new BadCredentialsException("Credenciais inválidas.");
        }

        return jwtService.generateToken(usuario);
    }

    @Transactional(readOnly = true)
    public UserResponse me(String email) {
        RegistroModel usuario = usuarioRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new BadCredentialsException("Credenciais inválidas."));
        return UserResponse.from(usuario);
    }

}
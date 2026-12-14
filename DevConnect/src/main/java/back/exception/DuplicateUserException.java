package back.exception;

public class DuplicateUserException extends RuntimeException {

    public DuplicateUserException() {
        super("Email ou nome de usuário já cadastrado.");
    }

    public DuplicateUserException(String message) {
        super(message);
    }
}

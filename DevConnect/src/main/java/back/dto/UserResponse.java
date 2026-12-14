package back.dto;

import back.model.RegistroModel;

public record UserResponse(Long id, String nome, String nickname, String email) {

    public static UserResponse from(RegistroModel usuario) {
        return new UserResponse(
                usuario.getId(),
                usuario.getNome(),
                usuario.getNickname(),
                usuario.getEmail()
        );
    }
}

package back.dto;

public record UserSummaryResponse(
        Long id,
        String nome,
        String nickname,
        String avatarUrl,
        boolean following) {
}

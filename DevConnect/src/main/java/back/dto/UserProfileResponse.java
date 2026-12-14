package back.dto;

public record UserProfileResponse(
        Long id,
        String nome,
        String nickname,
        String bio,
        String avatarUrl,
        long postCount,
        long followerCount,
        long followingCount,
        boolean following,
        boolean ownProfile) {
}

package back.dto;

public record FollowResponse(
        boolean following,
        long targetFollowerCount,
        long currentFollowingCount) {
}

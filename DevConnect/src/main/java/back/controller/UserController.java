package back.controller;

import back.dto.FollowResponse;
import back.dto.PageResponse;
import back.dto.UserProfileResponse;
import back.dto.UserProfileUpdateRequest;
import back.dto.UserSummaryResponse;
import back.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> me(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(userService.getMe(jwt.getSubject()));
    }

    @PutMapping("/me/profile")
    public ResponseEntity<UserProfileResponse> updateProfile(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UserProfileUpdateRequest request) {
        return ResponseEntity.ok(userService.updateProfile(jwt.getSubject(), request));
    }

    @GetMapping("/search")
    public ResponseEntity<PageResponse<UserSummaryResponse>> search(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(userService.search(query, jwt.getSubject(), page, size));
    }

    @GetMapping("/{id}/profile")
    public ResponseEntity<UserProfileResponse> profile(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(userService.getProfile(id, jwt.getSubject()));
    }

    @PostMapping("/{id}/follow")
    public ResponseEntity<FollowResponse> follow(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(userService.follow(id, jwt.getSubject()));
    }

    @DeleteMapping("/{id}/follow")
    public ResponseEntity<FollowResponse> unfollow(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(userService.unfollow(id, jwt.getSubject()));
    }

    @GetMapping("/{id}/followers")
    public ResponseEntity<PageResponse<UserSummaryResponse>> followers(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(userService.followers(id, jwt.getSubject(), page, size));
    }

    @GetMapping("/{id}/following")
    public ResponseEntity<PageResponse<UserSummaryResponse>> following(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(userService.following(id, jwt.getSubject(), page, size));
    }
}

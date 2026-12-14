package back.service;

import back.dto.FollowResponse;
import back.dto.PageResponse;
import back.dto.UserProfileResponse;
import back.dto.UserProfileUpdateRequest;
import back.dto.UserSummaryResponse;
import back.exception.AvatarStorageException;
import back.exception.DuplicateUserException;
import back.exception.InvalidUserRequestException;
import back.exception.UserNotFoundException;
import back.model.RegistroModel;
import back.model.UserFollow;
import back.repository.UsuarioRepository;
import back.repository.UserFollowRepository;
import back.storage.AvatarStorage;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class UserService {

    private static final Logger LOGGER = LoggerFactory.getLogger(UserService.class);
    private static final int MAX_PAGE_SIZE = 50;

    private final UsuarioRepository usuarioRepository;
    private final UserFollowRepository followRepository;
    private final AvatarStorage avatarStorage;

    public UserService(
            UsuarioRepository usuarioRepository,
            UserFollowRepository followRepository,
            AvatarStorage avatarStorage) {
        this.usuarioRepository = usuarioRepository;
        this.followRepository = followRepository;
        this.avatarStorage = avatarStorage;
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getMe(String email) {
        RegistroModel user = findByEmail(email);
        return profileFor(user, user.getId());
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(Long userId, String currentUserEmail) {
        RegistroModel currentUser = findByEmail(currentUserEmail);
        return profileFor(findById(userId), currentUser.getId());
    }

    @Transactional(readOnly = true)
    public PageResponse<UserSummaryResponse> search(
            String query,
            String currentUserEmail,
            int page,
            int size) {
        String normalizedQuery = query == null ? "" : query.strip();
        if (normalizedQuery.isEmpty() || normalizedQuery.length() > 80) {
            throw new InvalidUserRequestException("A busca deve conter de 1 a 80 caracteres.");
        }

        RegistroModel currentUser = findByEmail(currentUserEmail);
        Page<RegistroModel> users = usuarioRepository.searchPublicProfiles(
                normalizedQuery,
                currentUser.getId(),
                pageRequest(page, size));
        return mapUserPage(users, currentUser.getId());
    }

    @Transactional
    public FollowResponse follow(Long targetId, String currentUserEmail) {
        RegistroModel follower = findByEmail(currentUserEmail);
        RegistroModel following = findById(targetId);
        if (follower.getId().equals(following.getId())) {
            throw new InvalidUserRequestException("Você não pode seguir a si mesmo.");
        }
        if (!followRepository.existsByFollower_IdAndFollowing_Id(follower.getId(), following.getId())) {
            followRepository.save(new UserFollow(follower, following));
        }
        return followState(follower.getId(), following.getId());
    }

    @Transactional
    public FollowResponse unfollow(Long targetId, String currentUserEmail) {
        RegistroModel follower = findByEmail(currentUserEmail);
        RegistroModel following = findById(targetId);
        if (follower.getId().equals(following.getId())) {
            throw new InvalidUserRequestException("Você não pode deixar de seguir a si mesmo.");
        }
        followRepository.deleteByFollower_IdAndFollowing_Id(follower.getId(), following.getId());
        return followState(follower.getId(), following.getId());
    }

    @Transactional(readOnly = true)
    public PageResponse<UserSummaryResponse> followers(
            Long userId,
            String currentUserEmail,
            int page,
            int size) {
        findById(userId);
        RegistroModel currentUser = findByEmail(currentUserEmail);
        Page<RegistroModel> users = followRepository.findFollowerUsers(userId, pageRequest(page, size));
        return mapUserPage(users, currentUser.getId());
    }

    @Transactional(readOnly = true)
    public PageResponse<UserSummaryResponse> following(
            Long userId,
            String currentUserEmail,
            int page,
            int size) {
        findById(userId);
        RegistroModel currentUser = findByEmail(currentUserEmail);
        Page<RegistroModel> users = followRepository.findFollowedUsers(userId, pageRequest(page, size));
        return mapUserPage(users, currentUser.getId());
    }

    @Transactional
    public UserProfileResponse updateProfile(String currentUserEmail, UserProfileUpdateRequest request) {
        RegistroModel user = findByEmail(currentUserEmail);
        String nickname = request.nickname().strip().toLowerCase(java.util.Locale.ROOT);
        usuarioRepository.findByNicknameIgnoreCase(nickname)
                .filter(existing -> !existing.getId().equals(user.getId()))
                .ifPresent(existing -> {
                    throw new DuplicateUserException("Esse nome de usuário já está em uso.");
                });

        user.setNome(request.nome().strip());
        user.setNickname(nickname);
        user.setBio(request.bio() == null || request.bio().isBlank() ? null : request.bio().strip());
        return profileFor(usuarioRepository.save(user), user.getId());
    }

    @Transactional
    public UserProfileResponse uploadAvatar(String currentUserEmail, MultipartFile file) {
        RegistroModel user = findByEmail(currentUserEmail);
        String newKey = avatarStorage.store(file);
        String oldKey = user.getAvatarKey();
        user.setAvatarKey(newKey);
        usuarioRepository.save(user);
        scheduleAvatarCleanup(newKey, oldKey);
        return profileFor(user, user.getId());
    }

    @Transactional
    public UserProfileResponse removeAvatar(String currentUserEmail) {
        RegistroModel user = findByEmail(currentUserEmail);
        String oldKey = user.getAvatarKey();
        if (oldKey != null) {
            user.setAvatarKey(null);
            usuarioRepository.save(user);
            scheduleAvatarCleanup(null, oldKey);
        }
        return profileFor(user, user.getId());
    }

    @Transactional(readOnly = true)
    public AvatarStorage.AvatarFile getAvatar(Long userId) {
        RegistroModel user = findById(userId);
        if (user.getAvatarKey() == null) {
            throw new UserNotFoundException();
        }
        return avatarStorage.load(user.getAvatarKey());
    }

    private UserProfileResponse profileFor(RegistroModel user, Long currentUserId) {
        boolean ownProfile = user.getId().equals(currentUserId);
        boolean following = !ownProfile
                && followRepository.existsByFollower_IdAndFollowing_Id(currentUserId, user.getId());
        String avatarUrl = user.getAvatarKey() == null
                ? null
                : "/api/users/" + user.getId() + "/avatar";
        return new UserProfileResponse(
                user.getId(),
                user.getNome(),
                user.getNickname(),
                user.getBio(),
                avatarUrl,
                0,
                followRepository.countByFollowing_Id(user.getId()),
                followRepository.countByFollower_Id(user.getId()),
                following,
                ownProfile);
    }

    private FollowResponse followState(Long followerId, Long followingId) {
        return new FollowResponse(
                followRepository.existsByFollower_IdAndFollowing_Id(followerId, followingId),
                followRepository.countByFollowing_Id(followingId),
                followRepository.countByFollower_Id(followerId));
    }

    private PageResponse<UserSummaryResponse> mapUserPage(Page<RegistroModel> page, Long currentUserId) {
        List<Long> userIds = page.getContent().stream().map(RegistroModel::getId).toList();
        Set<Long> followingIds = userIds.isEmpty()
                ? Set.of()
                : followRepository.findFollowingIds(currentUserId, userIds).stream().collect(Collectors.toSet());
        return PageResponse.from(page.map(user -> new UserSummaryResponse(
                user.getId(),
                user.getNome(),
                user.getNickname(),
                user.getAvatarKey() == null ? null : "/api/users/" + user.getId() + "/avatar",
                followingIds.contains(user.getId()))));
    }

    private RegistroModel findByEmail(String email) {
        return usuarioRepository.findByEmailIgnoreCase(email).orElseThrow(UserNotFoundException::new);
    }

    private RegistroModel findById(Long id) {
        return usuarioRepository.findById(id).orElseThrow(UserNotFoundException::new);
    }

    private static PageRequest pageRequest(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidUserRequestException("A paginação exige page >= 0 e size entre 1 e 50.");
        }
        return PageRequest.of(page, size);
    }

    private void scheduleAvatarCleanup(String newKey, String oldKey) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                String keyToDelete = status == STATUS_COMMITTED ? oldKey : newKey;
                if (keyToDelete == null) {
                    return;
                }
                try {
                    avatarStorage.delete(keyToDelete);
                } catch (AvatarStorageException exception) {
                    LOGGER.warn("Avatar file cleanup failed after transaction completion.");
                }
            }
        });
    }
}

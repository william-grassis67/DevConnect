package back.repository;

import back.model.RegistroModel;
import back.model.UserFollow;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface UserFollowRepository extends JpaRepository<UserFollow, Long> {

    boolean existsByFollower_IdAndFollowing_Id(Long followerId, Long followingId);

    long countByFollowing_Id(Long userId);

    long countByFollower_Id(Long userId);

    long deleteByFollower_IdAndFollowing_Id(Long followerId, Long followingId);

    @Query(
            value = "select f.follower from UserFollow f where f.following.id = :userId order by f.follower.nickname asc",
            countQuery = "select count(f) from UserFollow f where f.following.id = :userId")
    Page<RegistroModel> findFollowerUsers(@Param("userId") Long userId, Pageable pageable);

    @Query(
            value = "select f.following from UserFollow f where f.follower.id = :userId order by f.following.nickname asc",
            countQuery = "select count(f) from UserFollow f where f.follower.id = :userId")
    Page<RegistroModel> findFollowedUsers(@Param("userId") Long userId, Pageable pageable);

    @Query("""
            select f.following.id from UserFollow f
            where f.follower.id = :followerId and f.following.id in :followingIds
            """)
    List<Long> findFollowingIds(
            @Param("followerId") Long followerId,
            @Param("followingIds") List<Long> followingIds);
}

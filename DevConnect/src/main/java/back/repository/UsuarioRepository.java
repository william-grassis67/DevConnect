package back.repository;

import back.model.RegistroModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface UsuarioRepository extends JpaRepository<RegistroModel, Long> {

    Optional<RegistroModel> findByEmail(String email);

    Optional<RegistroModel> findByEmailIgnoreCase(String email);

    @Query("select u from RegistroModel u where lower(u.nickname) = lower(:username)")
    Optional<RegistroModel> findByUsername(@Param("username") String username);

    Optional<RegistroModel> findByNicknameIgnoreCase(String nickname);

    boolean existsByEmail(String email);

    boolean existsByEmailIgnoreCase(String email);

    @Query("select count(u) > 0 from RegistroModel u where lower(u.nickname) = lower(:username)")
    boolean existsByUsername(@Param("username") String username);

    boolean existsByNicknameIgnoreCase(String nickname);

    @Query("""
            select u from RegistroModel u
            where u.id <> :excludedUserId
              and (lower(u.nickname) like lower(concat('%', :query, '%'))
                   or lower(u.nome) like lower(concat('%', :query, '%')))
            order by u.nickname asc
            """)
    Page<RegistroModel> searchPublicProfiles(
            @Param("query") String query,
            @Param("excludedUserId") Long excludedUserId,
            Pageable pageable);
}
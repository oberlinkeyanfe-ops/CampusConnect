package cm.uy1.inf4057.auth.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<User> findByMatricule(String matricule);

    boolean existsByRole(Role role);

    java.util.List<User> findByRoleInOrderByLastNameAscFirstNameAsc(java.util.Collection<Role> roles);
}

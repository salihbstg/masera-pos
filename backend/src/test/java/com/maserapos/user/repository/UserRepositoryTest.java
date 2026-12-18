package com.maserapos.user.repository;

import com.maserapos.company.entity.Company;
import com.maserapos.company.repository.CompanyRepository;
import com.maserapos.role.entity.Role;
import com.maserapos.role.repository.RoleRepository;
import com.maserapos.support.PostgresRepositoryTest;
import com.maserapos.user.entity.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.UUID;

import static com.maserapos.support.TestData.company;
import static com.maserapos.support.TestData.role;
import static com.maserapos.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@PostgresRepositoryTest
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private CompanyRepository companyRepository;
    @Autowired
    private EntityManager em;
    @Autowired
    private JdbcTemplate jdbc;

    private Company companyA;
    private Company companyB;
    private Role roleA;
    private Role roleB;

    @BeforeEach
    void setUp() {
        companyA = companyRepository.saveAndFlush(company("Company A"));
        companyB = companyRepository.saveAndFlush(company("Company B"));
        roleA = roleRepository.saveAndFlush(role(companyA, "waiter"));
        roleB = roleRepository.saveAndFlush(role(companyB, "waiter"));
    }

    @Test
    void save_newUser_generatesUuid() {
        User saved = userRepository.saveAndFlush(user(companyA, roleA, "ali"));

        assertThat(saved.getUuid()).isNotNull();
    }

    @Test
    void save_newUser_prePersistSetsActiveAndTimestamps() {
        Instant before = Instant.now();

        User saved = userRepository.saveAndFlush(user(companyA, roleA, "ali"));

        assertThat(saved.getIsActive()).isTrue();
        assertThat(saved.getCreatedAt()).isAfterOrEqualTo(before);
        assertThat(saved.getUpdatedAt()).isAfterOrEqualTo(before);
    }

    @Test
    void update_existingUser_preUpdateRefreshesUpdatedAt() throws InterruptedException {
        User saved = userRepository.saveAndFlush(user(companyA, roleA, "ali"));
        Instant firstUpdatedAt = saved.getUpdatedAt();
        Thread.sleep(5);

        saved.setUsername("veli");
        userRepository.saveAndFlush(saved);

        assertThat(saved.getUpdatedAt()).isAfter(firstUpdatedAt);
    }

    @Test
    void save_user_companyAndRoleRelationsAreReadBack() {
        User saved = userRepository.saveAndFlush(user(companyA, roleA, "ali"));
        em.clear();

        User found = userRepository.findById(saved.getUuid()).orElseThrow();

        assertThat(found.getCompany().getUuid()).isEqualTo(companyA.getUuid());
        assertThat(found.getRole().getUuid()).isEqualTo(roleA.getUuid());
        assertThat(found.getRole().getName()).isEqualTo("waiter");
        assertThat(found.getCreatedBy()).isNull();
    }

    @Test
    void save_userWithCreatedBy_selfReferenceIsReadBack() {
        User boss = userRepository.saveAndFlush(user(companyA, roleA, "boss"));
        User employee = user(companyA, roleA, "employee");
        employee.setCreatedBy(boss);
        employee = userRepository.saveAndFlush(employee);
        em.clear();

        User found = userRepository.findById(employee.getUuid()).orElseThrow();

        assertThat(found.getCreatedBy().getUuid()).isEqualTo(boss.getUuid());
    }

    @Test
    void save_sameUsernameInSameCompany_violatesUniqueConstraint() {
        userRepository.saveAndFlush(user(companyA, roleA, "ali"));

        assertThatThrownBy(() -> userRepository.saveAndFlush(user(companyA, roleA, "ali")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_sameUsernameInDifferentCompanies_isAllowed() {
        userRepository.saveAndFlush(user(companyA, roleA, "ali"));
        userRepository.saveAndFlush(user(companyB, roleB, "ali"));

        assertThat(userRepository.existsByCompany_UuidAndUsernameIgnoreCase(companyA.getUuid(), "ali")).isTrue();
        assertThat(userRepository.existsByCompany_UuidAndUsernameIgnoreCase(companyB.getUuid(), "ali")).isTrue();
    }

    @Test
    void save_usernamesDifferingOnlyByCase_violateCaseInsensitiveUniqueIndex() {
        // V8: kural servis kontrolünün yanında veritabanında da geçerlidir (I/İ/i dahil, dil ayarından bağımsız).
        userRepository.saveAndFlush(user(companyA, roleA, "Ali"));

        assertThatThrownBy(() -> userRepository.saveAndFlush(user(companyA, roleA, "ALI")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_createdByUserOfAnotherCompany_violatesCompositeForeignKey() {
        User creatorOfB = userRepository.saveAndFlush(user(companyB, roleB, "boss"));
        User user = user(companyA, roleA, "ali");
        user.setCreatedBy(creatorOfB);

        assertThatThrownBy(() -> userRepository.saveAndFlush(user))
                .isInstanceOf(DataIntegrityViolationException.class)
                // logServerErrorDetail=false: satır değerleri hata mesajına (ve loglara) girmez.
                .hasMessageNotContaining(creatorOfB.getUuid().toString());
    }

    @Test
    void save_userWithRoleOfAnotherCompany_violatesCompositeForeignKey() {
        assertThatThrownBy(() -> userRepository.saveAndFlush(user(companyA, roleB, "ali")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_userWithoutCompany_violatesNotNullConstraint() {
        assertThatThrownBy(() -> userRepository.saveAndFlush(user(null, roleA, "ali")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_userWithoutRole_violatesNotNullConstraint() {
        assertThatThrownBy(() -> userRepository.saveAndFlush(user(companyA, null, "ali")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_userWithoutUsername_violatesNotNullConstraint() {
        assertThatThrownBy(() -> userRepository.saveAndFlush(user(companyA, roleA, null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_userWithoutPassword_violatesNotNullConstraint() {
        User user = user(companyA, roleA, "ali");
        user.setPassword(null);

        assertThatThrownBy(() -> userRepository.saveAndFlush(user))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_usernameLongerThan50Chars_violatesLengthConstraint() {
        assertThatThrownBy(() -> userRepository.saveAndFlush(user(companyA, roleA, "x".repeat(51))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_userWithNonExistingCreator_violatesForeignKey() {
        User user = user(companyA, roleA, "ali");
        user.setCreatedBy(em.getReference(User.class, UUID.randomUUID()));

        assertThatThrownBy(() -> userRepository.saveAndFlush(user))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deleteRole_assignedToUser_violatesForeignKey() {
        userRepository.saveAndFlush(user(companyA, roleA, "ali"));

        assertThatThrownBy(() -> jdbc.update("delete from roles where uuid = ?", roleA.getUuid()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deleteCompany_withUsers_violatesForeignKey() {
        userRepository.saveAndFlush(user(companyA, roleA, "ali"));

        assertThatThrownBy(() -> jdbc.update("delete from companies where uuid = ?", companyA.getUuid()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deleteCreator_referencedByCreatedBy_violatesForeignKey() {
        User boss = userRepository.saveAndFlush(user(companyA, roleA, "boss"));
        User employee = user(companyA, roleA, "employee");
        employee.setCreatedBy(boss);
        userRepository.saveAndFlush(employee);

        assertThatThrownBy(() -> jdbc.update("delete from users where uuid = ?", boss.getUuid()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void existsByCompanyAndUsernameIgnoreCase_asciiNameWithoutDottedI_matchesDifferentCase() {
        userRepository.saveAndFlush(user(companyA, roleA, "Bob"));

        assertThat(userRepository.existsByCompany_UuidAndUsernameIgnoreCase(companyA.getUuid(), "BOB")).isTrue();
        assertThat(userRepository.existsByCompany_UuidAndUsernameIgnoreCase(companyB.getUuid(), "bob")).isFalse();
    }

    @Test
    void existsByCompanyAndUsernameIgnoreCase_differentCase_matchesOnlyInSameCompany() {
        userRepository.saveAndFlush(user(companyA, roleA, "Ali"));

        assertThat(userRepository.existsByCompany_UuidAndUsernameIgnoreCase(companyA.getUuid(), "ALI")).isTrue();
        assertThat(userRepository.existsByCompany_UuidAndUsernameIgnoreCase(companyB.getUuid(), "ali")).isFalse();
    }

    @Test
    void existsByCompanyAndUsernameIgnoreCaseAndUuidNot_excludesGivenUser() {
        User ali = userRepository.saveAndFlush(user(companyA, roleA, "ali"));
        User veli = userRepository.saveAndFlush(user(companyA, roleA, "veli"));

        assertThat(userRepository.existsByCompany_UuidAndUsernameIgnoreCaseAndUuidNot(companyA.getUuid(), "ali", ali.getUuid())).isFalse();
        assertThat(userRepository.existsByCompany_UuidAndUsernameIgnoreCaseAndUuidNot(companyA.getUuid(), "ali", veli.getUuid())).isTrue();
    }

    @Test
    void existsByRoleUuid_roleWithUser_returnsTrueAndUnusedRole_returnsFalse() {
        userRepository.saveAndFlush(user(companyA, roleA, "ali"));

        assertThat(userRepository.existsByRole_Uuid(roleA.getUuid())).isTrue();
        assertThat(userRepository.existsByRole_Uuid(roleB.getUuid())).isFalse();
    }

    @Test
    void findAllWithSpecification_filtersByCompanyAndActiveFlag() {
        User aliA = userRepository.saveAndFlush(user(companyA, roleA, "ali"));
        User inactiveA = userRepository.saveAndFlush(user(companyA, roleA, "veli"));
        inactiveA.setIsActive(false);
        userRepository.saveAndFlush(inactiveA);
        userRepository.saveAndFlush(user(companyB, roleB, "ali"));

        Specification<User> spec = (root, query, cb) -> cb.and(
                cb.equal(root.get("company").get("uuid"), companyA.getUuid()),
                cb.equal(root.get("isActive"), true));

        var page = userRepository.findAll(spec, PageRequest.of(0, 10));

        assertThat(page.getContent()).extracting(User::getUuid).containsExactly(aliA.getUuid());
    }

    @Test
    void findByUuidAndCompanyUuid_returnsUserOnlyForItsOwnCompany() {
        User ali = userRepository.saveAndFlush(user(companyA, roleA, "ali"));

        assertThat(userRepository.findByUuidAndCompany_Uuid(ali.getUuid(), companyA.getUuid())).isPresent();
        assertThat(userRepository.findByUuidAndCompany_Uuid(ali.getUuid(), companyB.getUuid())).isEmpty();
    }
}

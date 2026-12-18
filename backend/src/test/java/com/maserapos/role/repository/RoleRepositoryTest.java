package com.maserapos.role.repository;

import com.maserapos.company.entity.Company;
import com.maserapos.company.repository.CompanyRepository;
import com.maserapos.role.entity.Role;
import com.maserapos.support.PostgresRepositoryTest;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.domain.PageRequest;

import java.util.UUID;

import static com.maserapos.support.TestData.company;
import static com.maserapos.support.TestData.role;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@PostgresRepositoryTest
class RoleRepositoryTest {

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

    @BeforeEach
    void setUp() {
        companyA = companyRepository.saveAndFlush(company("Company A"));
        companyB = companyRepository.saveAndFlush(company("Company B"));
    }

    @Test
    void save_newRole_generatesUuid() {
        Role saved = roleRepository.saveAndFlush(role(companyA, "waiter"));

        assertThat(saved.getUuid()).isNotNull();
    }

    @Test
    void save_role_manyToOneCompanyIsPersistedAndReadBack() {
        Role saved = roleRepository.saveAndFlush(role(companyA, "waiter"));
        em.clear();

        Role found = roleRepository.findById(saved.getUuid()).orElseThrow();

        assertThat(found.getCompany().getUuid()).isEqualTo(companyA.getUuid());
        assertThat(found.getName()).isEqualTo("waiter");
    }

    @Test
    void save_sameNameInSameCompany_violatesUniqueConstraint() {
        roleRepository.saveAndFlush(role(companyA, "waiter"));

        assertThatThrownBy(() -> roleRepository.saveAndFlush(role(companyA, "waiter")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_sameNameInDifferentCompanies_isAllowed() {
        roleRepository.saveAndFlush(role(companyA, "waiter"));
        roleRepository.saveAndFlush(role(companyB, "waiter"));

        assertThat(roleRepository.findAllByCompany_Uuid(companyA.getUuid(), PageRequest.of(0, 10)).getContent()).hasSize(1);
        assertThat(roleRepository.findAllByCompany_Uuid(companyB.getUuid(), PageRequest.of(0, 10)).getContent()).hasSize(1);
    }

    @Test
    void save_sameNameDifferingOnlyByCase_violatesCaseInsensitiveUniqueIndex() {
        // V8: kural servis kontrolünün yanında veritabanında da geçerlidir (I/İ/i dahil, dil ayarından bağımsız).
        roleRepository.saveAndFlush(role(companyA, "Waiter"));

        assertThatThrownBy(() -> roleRepository.saveAndFlush(role(companyA, "WAITER")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_roleWithoutCompany_violatesNotNullConstraint() {
        assertThatThrownBy(() -> roleRepository.saveAndFlush(role(null, "orphan")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_roleWithoutName_violatesNotNullConstraint() {
        assertThatThrownBy(() -> roleRepository.saveAndFlush(role(companyA, null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_roleNameLongerThan50Chars_violatesLengthConstraint() {
        assertThatThrownBy(() -> roleRepository.saveAndFlush(role(companyA, "x".repeat(51))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_roleReferencingNonExistingCompany_violatesForeignKey() {
        Company ghost = em.getReference(Company.class, UUID.randomUUID());

        assertThatThrownBy(() -> roleRepository.saveAndFlush(role(ghost, "ghost")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void existsByCompanyAndNameIgnoreCase_differentCase_returnsTrueOnlyForSameCompany() {
        roleRepository.saveAndFlush(role(companyA, "Waiter"));

        assertThat(roleRepository.existsByCompany_UuidAndNameIgnoreCase(companyA.getUuid(), "WAITER")).isTrue();
        assertThat(roleRepository.existsByCompany_UuidAndNameIgnoreCase(companyB.getUuid(), "waiter")).isFalse();
    }

    @Test
    void existsByCompanyAndNameIgnoreCaseAndUuidNot_ownRole_returnsFalseAndOtherRole_returnsTrue() {
        Role mine = roleRepository.saveAndFlush(role(companyA, "waiter"));
        Role other = roleRepository.saveAndFlush(role(companyA, "cashier"));

        assertThat(roleRepository.existsByCompany_UuidAndNameIgnoreCaseAndUuidNot(companyA.getUuid(), "waiter", mine.getUuid())).isFalse();
        assertThat(roleRepository.existsByCompany_UuidAndNameIgnoreCaseAndUuidNot(companyA.getUuid(), "waiter", other.getUuid())).isTrue();
    }

    @Test
    void findAllByCompanyUuid_returnsOnlyRolesOfThatCompany() {
        roleRepository.saveAndFlush(role(companyA, "waiter"));
        roleRepository.saveAndFlush(role(companyA, "cashier"));
        roleRepository.saveAndFlush(role(companyB, "chef"));

        var page = roleRepository.findAllByCompany_Uuid(companyA.getUuid(), PageRequest.of(0, 10));

        assertThat(page.getContent()).extracting(Role::getName).containsExactlyInAnyOrder("waiter", "cashier");
    }

    @Test
    void existsByCompanyAndNameIgnoreCase_asciiNameWithoutDottedI_matchesDifferentCase() {
        roleRepository.saveAndFlush(role(companyA, "Chef"));

        assertThat(roleRepository.existsByCompany_UuidAndNameIgnoreCase(companyA.getUuid(), "CHEF")).isTrue();
        assertThat(roleRepository.existsByCompany_UuidAndNameIgnoreCase(companyB.getUuid(), "chef")).isFalse();
    }

    @Test
    void deleteCompany_withExistingRole_violatesForeignKey() {
        roleRepository.saveAndFlush(role(companyA, "waiter"));

        assertThatThrownBy(() -> jdbc.update("delete from companies where uuid = ?", companyA.getUuid()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findByUuidAndCompanyUuid_returnsRoleOnlyForItsOwnCompany() {
        Role role = roleRepository.saveAndFlush(role(companyA, "waiter"));

        assertThat(roleRepository.findByUuidAndCompany_Uuid(role.getUuid(), companyA.getUuid())).isPresent();
        assertThat(roleRepository.findByUuidAndCompany_Uuid(role.getUuid(), companyB.getUuid())).isEmpty();
    }
}

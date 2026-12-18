package com.maserapos.company.repository;

import com.maserapos.company.entity.Company;
import com.maserapos.support.PostgresRepositoryTest;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;

import static com.maserapos.support.TestData.company;
import static com.maserapos.support.TestData.unique;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@PostgresRepositoryTest
class CompanyRepositoryTest {

    @Autowired
    private CompanyRepository companyRepository;
    @Autowired
    private EntityManager em;

    @Test
    void save_newCompany_generatesUuid() {
        Company saved = companyRepository.saveAndFlush(company("Masera"));

        assertThat(saved.getUuid()).isNotNull();
    }

    @Test
    void save_twoCompanies_generateDifferentUuids() {
        Company first = companyRepository.saveAndFlush(company("A company"));
        Company second = companyRepository.saveAndFlush(company("B company"));

        assertThat(first.getUuid()).isNotEqualTo(second.getUuid());
    }

    @Test
    void save_newCompany_prePersistSetsActiveAndTimestamps() {
        Instant before = Instant.now();

        Company saved = companyRepository.saveAndFlush(company("Masera"));

        assertThat(saved.getIsActive()).isTrue();
        assertThat(saved.getCreatedAt()).isAfterOrEqualTo(before);
        assertThat(saved.getUpdatedAt()).isAfterOrEqualTo(before);
    }

    @Test
    void save_companyMarkedInactiveBeforePersist_isForcedActiveByPrePersist() {
        Company company = company("Masera");
        company.setIsActive(false);

        Company saved = companyRepository.saveAndFlush(company);

        assertThat(saved.getIsActive()).isTrue();
    }

    @Test
    void update_existingCompany_preUpdateRefreshesUpdatedAtButKeepsCreatedAt() throws InterruptedException {
        Company saved = companyRepository.saveAndFlush(company("Masera"));
        Instant createdAt = saved.getCreatedAt();
        Instant firstUpdatedAt = saved.getUpdatedAt();
        Thread.sleep(5);

        saved.setCompanyName("Masera Renamed");
        companyRepository.saveAndFlush(saved);

        assertThat(saved.getUpdatedAt()).isAfter(firstUpdatedAt);
        assertThat(saved.getCreatedAt()).isEqualTo(createdAt);
    }

    @Test
    void save_persistedCompany_canBeReadBackWithAllFields() {
        Company company = company("Masera");
        company.setPhone("+905551234567");
        Company saved = companyRepository.saveAndFlush(company);
        em.clear();

        Company found = companyRepository.findById(saved.getUuid()).orElseThrow();

        assertThat(found.getCompanyName()).isEqualTo("Masera");
        assertThat(found.getContactEmail()).isEqualTo(company.getContactEmail());
        assertThat(found.getPhone()).isEqualTo("+905551234567");
    }

    @Test
    void save_duplicateContactEmail_violatesUniqueConstraint() {
        Company first = company("First");
        companyRepository.saveAndFlush(first);
        Company second = company("Second");
        second.setContactEmail(first.getContactEmail());

        assertThatThrownBy(() -> companyRepository.saveAndFlush(second))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_duplicatePhone_violatesUniqueConstraint() {
        Company first = company("First");
        first.setPhone("+905551234567");
        companyRepository.saveAndFlush(first);
        Company second = company("Second");
        second.setPhone("+905551234567");

        assertThatThrownBy(() -> companyRepository.saveAndFlush(second))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_multipleCompaniesWithoutPhone_areAllowed() {
        companyRepository.saveAndFlush(company("First"));
        companyRepository.saveAndFlush(company("Second"));

        assertThat(companyRepository.count()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void save_sameCompanyNameWithDifferentEmail_isAllowed() {
        String name = unique("Same Name");
        companyRepository.saveAndFlush(company(name));
        companyRepository.saveAndFlush(company(name));

        assertThat(companyRepository.findAll()).filteredOn(c -> name.equals(c.getCompanyName())).hasSize(2);
    }

    @Test
    void save_nullCompanyName_violatesNotNullConstraint() {
        Company company = company(null);

        assertThatThrownBy(() -> companyRepository.saveAndFlush(company))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_nullContactEmail_violatesNotNullConstraint() {
        Company company = company("Masera");
        company.setContactEmail(null);

        assertThatThrownBy(() -> companyRepository.saveAndFlush(company))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_companyNameLongerThan50Chars_violatesLengthConstraint() {
        Company company = company("x".repeat(51));

        assertThatThrownBy(() -> companyRepository.saveAndFlush(company))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void existsByContactEmailIgnoreCase_differentCase_returnsTrue() {
        Company saved = companyRepository.saveAndFlush(company("Masera"));

        assertThat(companyRepository.existsByContactEmailIgnoreCase(saved.getContactEmail().toUpperCase())).isTrue();
    }

    @Test
    void existsByContactEmailIgnoreCase_unknownEmail_returnsFalse() {
        assertThat(companyRepository.existsByContactEmailIgnoreCase("nobody-" + unique("x") + "@example.com")).isFalse();
    }

    @Test
    void existsByContactEmailIgnoreCaseAndUuidNot_ownEmail_returnsFalse() {
        Company saved = companyRepository.saveAndFlush(company("Masera"));

        assertThat(companyRepository.existsByContactEmailIgnoreCaseAndUuidNot(saved.getContactEmail(), saved.getUuid())).isFalse();
    }

    @Test
    void existsByContactEmailIgnoreCaseAndUuidNot_emailOfOtherCompany_returnsTrue() {
        Company other = companyRepository.saveAndFlush(company("Other"));
        Company me = companyRepository.saveAndFlush(company("Me"));

        assertThat(companyRepository.existsByContactEmailIgnoreCaseAndUuidNot(other.getContactEmail(), me.getUuid())).isTrue();
    }

    @Test
    void existsByPhone_existingPhone_returnsTrue() {
        Company company = company("Masera");
        company.setPhone("+905550001122");
        companyRepository.saveAndFlush(company);

        assertThat(companyRepository.existsByPhone("+905550001122")).isTrue();
        assertThat(companyRepository.existsByPhone("+905550001199")).isFalse();
    }

    @Test
    void existsByPhoneAndUuidNot_ownPhone_returnsFalseAndOthersPhone_returnsTrue() {
        Company owner = company("Owner");
        owner.setPhone("+905550003344");
        owner = companyRepository.saveAndFlush(owner);
        Company other = companyRepository.saveAndFlush(company("Other"));

        assertThat(companyRepository.existsByPhoneAndUuidNot("+905550003344", owner.getUuid())).isFalse();
        assertThat(companyRepository.existsByPhoneAndUuidNot("+905550003344", other.getUuid())).isTrue();
    }

    @Test
    void findAllByIsActive_filtersByActiveFlag() {
        Company active = companyRepository.saveAndFlush(company("Active"));
        Company inactive = companyRepository.saveAndFlush(company("Inactive"));
        inactive.setIsActive(false);
        companyRepository.saveAndFlush(inactive);

        Page<Company> activePage = companyRepository.findAllByIsActive(true, PageRequest.of(0, 100));
        Page<Company> inactivePage = companyRepository.findAllByIsActive(false, PageRequest.of(0, 100));

        assertThat(activePage.getContent()).extracting(Company::getUuid).contains(active.getUuid()).doesNotContain(inactive.getUuid());
        assertThat(inactivePage.getContent()).extracting(Company::getUuid).contains(inactive.getUuid()).doesNotContain(active.getUuid());
    }
}

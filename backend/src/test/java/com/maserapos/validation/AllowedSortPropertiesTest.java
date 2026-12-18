package com.maserapos.validation;

import com.maserapos.exception.InvalidSortPropertyException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AllowedSortPropertiesTest {

    private static final Set<String> ALLOWED = Set.of("username", "createdAt");

    @Test
    void unsorted_isAccepted() {
        assertThatCode(() -> AllowedSortProperties.require(PageRequest.of(0, 10), ALLOWED)).doesNotThrowAnyException();
    }

    @Test
    void allowedProperties_inAnyDirectionAndCombination_areAccepted() {
        var pageable = PageRequest.of(0, 10, Sort.by(Sort.Order.desc("username"), Sort.Order.asc("createdAt")));

        assertThatCode(() -> AllowedSortProperties.require(pageable, ALLOWED)).doesNotThrowAnyException();
    }

    @Test
    void sensitiveProperty_isRejected() {
        var pageable = PageRequest.of(0, 10, Sort.by("password"));

        assertThatThrownBy(() -> AllowedSortProperties.require(pageable, ALLOWED))
                .isInstanceOf(InvalidSortPropertyException.class)
                .hasMessage("Geçersiz sıralama alanı: password");
    }

    @Test
    void oneDisallowedPropertyAmongAllowedOnes_isRejected() {
        var pageable = PageRequest.of(0, 10, Sort.by("username", "password"));

        assertThatThrownBy(() -> AllowedSortProperties.require(pageable, ALLOWED))
                .isInstanceOf(InvalidSortPropertyException.class);
    }

    @Test
    void propertyDiffersOnlyByCase_isRejected() {
        var pageable = PageRequest.of(0, 10, Sort.by("Username"));

        assertThatThrownBy(() -> AllowedSortProperties.require(pageable, ALLOWED))
                .isInstanceOf(InvalidSortPropertyException.class);
    }

    @Test
    void relationPath_isRejected() {
        var pageable = PageRequest.of(0, 10, Sort.by("company.companyName"));

        assertThatThrownBy(() -> AllowedSortProperties.require(pageable, ALLOWED))
                .isInstanceOf(InvalidSortPropertyException.class);
    }
}

package com.maserapos.support;

import com.maserapos.company.entity.Company;
import com.maserapos.role.entity.Role;
import com.maserapos.user.entity.User;

import java.util.UUID;

/** Test verisi üreten yardımcı fabrikalar. Her çağrı benzersiz email/telefon üretir. */
public final class TestData {

    private TestData() {
    }

    public static Company company(String name) {
        Company company = new Company();
        company.setCompanyName(name);
        company.setContactEmail(unique("mail") + "@example.com");
        return company;
    }

    public static Role role(Company company, String name) {
        Role role = new Role();
        role.setCompany(company);
        role.setName(name);
        return role;
    }

    public static User user(Company company, Role role, String username) {
        User user = new User();
        user.setCompany(company);
        user.setRole(role);
        user.setUsername(username);
        user.setPassword("$2a$10$hashedhashedhashedhashedhashedhashedhashedhashedhashedha");
        return user;
    }

    public static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
}

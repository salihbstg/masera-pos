package com.maserapos.role.mapper;

import com.maserapos.role.dto.RoleResponse;
import com.maserapos.role.entity.Role;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface RoleMapper {
    @Mapping(source = "company.uuid", target = "companyUuid")
    RoleResponse toResponse(Role role);
}

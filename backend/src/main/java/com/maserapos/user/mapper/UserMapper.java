package com.maserapos.user.mapper;

import com.maserapos.user.dto.UserResponse;
import com.maserapos.user.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface UserMapper {
    @Mapping(source = "company.uuid", target = "companyUuid")
    @Mapping(source = "role.uuid", target = "roleUuid")
    @Mapping(source = "role.name", target = "roleName")
    @Mapping(source = "createdBy.uuid", target = "createdByUuid")
    UserResponse toResponse(User user);
}

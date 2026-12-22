package ru.anbn.credit.users.api.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import ru.anbn.credit.users.api.dto.CreateUserRequest;
import ru.anbn.credit.users.api.dto.UserResponse;
import ru.anbn.credit.users.domain.model.User;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface UserApiMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "accountBalance", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    User toDomain(CreateUserRequest request);

    UserResponse toResponse(User user);
}

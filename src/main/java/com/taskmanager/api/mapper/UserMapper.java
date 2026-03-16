package com.taskmanager.api.mapper;

import com.taskmanager.api.model.UserResponse;
import com.taskmanager.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface UserMapper {

    UserResponse toResponse(User user);
}

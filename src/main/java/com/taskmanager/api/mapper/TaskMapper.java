package com.taskmanager.api.mapper;

import com.taskmanager.api.model.TaskResponse;
import com.taskmanager.entity.Task;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, uses = UserMapper.class)
public interface TaskMapper {

    TaskResponse toResponse(Task task);
}

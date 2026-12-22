package ru.anbn.credit.users.api.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ru.anbn.credit.users.api.dto.CreateUserRequest;
import ru.anbn.credit.users.api.dto.UserResponse;
import ru.anbn.credit.users.api.mapper.UserApiMapper;
import ru.anbn.credit.users.domain.model.User;
import ru.anbn.credit.users.domain.service.UserService;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final UserApiMapper apiMapper;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createUser(@Valid @RequestBody CreateUserRequest request) {
        User user = apiMapper.toDomain(request);
        User createdUser = userService.createUser(user);
        return apiMapper.toResponse(createdUser);
    }

    @GetMapping("/{id}")
    public UserResponse getUserById(@PathVariable Long id) {
        User user = userService.getUserById(id);
        return apiMapper.toResponse(user);
    }
}

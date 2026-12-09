package com.eventpro.api.controller;

import com.eventpro.api.dto.CreateAdminRequest;
import com.eventpro.api.dto.CreateAgentRequest;
import com.eventpro.api.dto.CreateClientRequest;
import com.eventpro.api.dto.CreateOrganizerRequest;
import com.eventpro.api.dto.UserResponse;
import com.eventpro.api.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "User registration and lookup for organizers, clients, agents, and admins")
public class UserController {

    private final UserService userService;

    @PostMapping("/organizers")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a new organizer")
    public UserResponse createOrganizer(@Valid @RequestBody CreateOrganizerRequest request) {
        return userService.createOrganizer(request);
    }

    @PostMapping("/clients")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a new client")
    public UserResponse createClient(@Valid @RequestBody CreateClientRequest request) {
        return userService.createClient(request);
    }

    @PostMapping("/agents")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a new control agent")
    public UserResponse createAgent(@Valid @RequestBody CreateAgentRequest request) {
        return userService.createAgent(request);
    }

    @PostMapping("/admins")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a new administrator")
    public UserResponse createAdmin(@Valid @RequestBody CreateAdminRequest request) {
        return userService.createAdmin(request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a user by ID")
    public UserResponse getById(@PathVariable Long id) {
        return userService.getById(id);
    }

    @GetMapping
    @Operation(summary = "List all users")
    public List<UserResponse> listAll() {
        return userService.listAll();
    }
}

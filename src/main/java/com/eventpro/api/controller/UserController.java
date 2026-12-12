package com.eventpro.api.controller;

import com.eventpro.api.dto.CreateAdminRequest;
import com.eventpro.api.dto.CreateAgentRequest;
import com.eventpro.api.dto.CreateClientRequest;
import com.eventpro.api.dto.CreateOrganizerRequest;
import com.eventpro.api.dto.UpdateUserRequest;
import com.eventpro.api.dto.UserResponse;
import com.eventpro.api.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Users", description = "User registration, lookup, update, and deletion for clients, organizers, agents, and admins")
public class UserController {

    private final UserService userService;

    @PostMapping("/organizers")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new organizer")
    public UserResponse createOrganizer(@Valid @RequestBody CreateOrganizerRequest request) {
        return userService.createOrganizer(request);
    }

    @PostMapping("/clients")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new client")
    public UserResponse createClient(@Valid @RequestBody CreateClientRequest request) {
        return userService.createClient(request);
    }

    @PostMapping("/agents")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new control agent")
    public UserResponse createAgent(@Valid @RequestBody CreateAgentRequest request) {
        return userService.createAgent(request);
    }

    @PostMapping("/admins")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new administrator")
    public UserResponse createAdmin(@Valid @RequestBody CreateAdminRequest request) {
        return userService.createAdmin(request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a user by ID")
    public UserResponse getById(@PathVariable Long id) {
        return userService.getById(id);
    }

    @GetMapping
    @Operation(summary = "Get all users with pagination and sorting")
    public Page<UserResponse> listAll(
            @ParameterObject @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return userService.listAll(pageable);
    }

    @GetMapping("/clients")
    @Operation(summary = "Get all clients with pagination and sorting")
    public Page<UserResponse> listClients(
            @ParameterObject @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return userService.listClients(pageable);
    }

    @GetMapping("/organizers")
    @Operation(summary = "Get all organizers with pagination and sorting")
    public Page<UserResponse> listOrganizers(
            @ParameterObject @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return userService.listOrganizers(pageable);
    }

    @GetMapping("/agents")
    @Operation(summary = "Get all control agents with pagination and sorting")
    public Page<UserResponse> listAgents(
            @ParameterObject @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return userService.listAgents(pageable);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a user")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest request) {
        return userService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a user")
    public void delete(@PathVariable Long id) {
        userService.delete(id);
    }
}

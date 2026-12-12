package com.eventpro.api.service;

import com.eventpro.api.dto.CreateAdminRequest;
import com.eventpro.api.dto.CreateAgentRequest;
import com.eventpro.api.dto.CreateClientRequest;
import com.eventpro.api.dto.CreateOrganizerRequest;
import com.eventpro.api.dto.UpdateUserRequest;
import com.eventpro.api.dto.UserResponse;
import com.eventpro.api.entity.Administrator;
import com.eventpro.api.entity.Client;
import com.eventpro.api.entity.ControlAgent;
import com.eventpro.api.entity.Organizer;
import com.eventpro.api.entity.User;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.InvalidRequestException;
import com.eventpro.api.exception.ResourceNotFoundException;
import com.eventpro.api.repository.AdministratorRepository;
import com.eventpro.api.repository.ClientRepository;
import com.eventpro.api.repository.ControlAgentRepository;
import com.eventpro.api.repository.OrganizerRepository;
import com.eventpro.api.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final OrganizerRepository organizerRepository;
    private final ClientRepository clientRepository;
    private final ControlAgentRepository controlAgentRepository;
    private final AdministratorRepository administratorRepository;

    @Transactional
    public UserResponse createOrganizer(CreateOrganizerRequest request) {
        String email = normalizeEmail(request.email());
        ensureEmailUnique(email);
        Organizer organizer = organizerRepository.save(Organizer.builder()
                .name(request.name().trim())
                .email(email)
                .organizationName(request.organizationName().trim())
                .build());
        return toResponse(organizer);
    }

    @Transactional
    public UserResponse createClient(CreateClientRequest request) {
        String email = normalizeEmail(request.email());
        ensureEmailUnique(email);
        Client client = clientRepository.save(Client.builder()
                .name(request.name().trim())
                .email(email)
                .phone(request.phone().trim())
                .build());
        return toResponse(client);
    }

    @Transactional
    public UserResponse createAgent(CreateAgentRequest request) {
        String email = normalizeEmail(request.email());
        ensureEmailUnique(email);
        ControlAgent agent = controlAgentRepository.save(ControlAgent.builder()
                .name(request.name().trim())
                .email(email)
                .build());
        return toResponse(agent);
    }

    @Transactional
    public UserResponse createAdmin(CreateAdminRequest request) {
        String email = normalizeEmail(request.email());
        ensureEmailUnique(email);
        Administrator admin = administratorRepository.save(Administrator.builder()
                .name(request.name().trim())
                .email(email)
                .build());
        return toResponse(admin);
    }

    @Transactional(readOnly = true)
    public UserResponse getById(Long id) {
        return toResponse(findUserOrThrow(id));
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> listAll(Pageable pageable) {
        return userRepository.findAll(pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> listClients(Pageable pageable) {
        return clientRepository.findAll(pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> listOrganizers(Pageable pageable) {
        return organizerRepository.findAll(pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> listAgents(Pageable pageable) {
        return controlAgentRepository.findAll(pageable).map(this::toResponse);
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest request) {
        User user = findUserOrThrow(id);
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new BusinessConflictException("Email already registered: " + email);
        }

        user.setName(request.name().trim());
        user.setEmail(email);

        if (user instanceof Organizer organizer && request.organizationName() != null) {
            if (request.organizationName().isBlank()) {
                throw new InvalidRequestException("organizationName must not be blank");
            }
            organizer.setOrganizationName(request.organizationName().trim());
        } else if (user instanceof Client client && request.phone() != null) {
            if (request.phone().isBlank()) {
                throw new InvalidRequestException("phone must not be blank");
            }
            client.setPhone(request.phone().trim());
        }

        return toResponse(userRepository.save(user));
    }

    @Transactional
    public void delete(Long id) {
        User user = findUserOrThrow(id);
        userRepository.delete(user);
        userRepository.flush();
    }

    private User findUserOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }

    private void ensureEmailUnique(String email) {
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new BusinessConflictException("Email already registered: " + email);
        }
    }

    private UserResponse toResponse(User user) {
        if (user instanceof Organizer org) {
            return new UserResponse(org.getId(), org.getName(), org.getEmail(), "ORGANISATEUR", org.getOrganizationName(), null);
        }
        if (user instanceof Client client) {
            return new UserResponse(client.getId(), client.getName(), client.getEmail(), "CLIENT", null, client.getPhone());
        }
        if (user instanceof ControlAgent agent) {
            return new UserResponse(agent.getId(), agent.getName(), agent.getEmail(), "AGENT", null, null);
        }
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), "ADMIN", null, null);
    }
}

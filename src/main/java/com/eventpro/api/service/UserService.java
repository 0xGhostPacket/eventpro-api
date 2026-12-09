package com.eventpro.api.service;

import com.eventpro.api.dto.CreateAdminRequest;
import com.eventpro.api.dto.CreateAgentRequest;
import com.eventpro.api.dto.CreateClientRequest;
import com.eventpro.api.dto.CreateOrganizerRequest;
import com.eventpro.api.dto.UserResponse;
import com.eventpro.api.entity.Administrator;
import com.eventpro.api.entity.Client;
import com.eventpro.api.entity.ControlAgent;
import com.eventpro.api.entity.Organizer;
import com.eventpro.api.entity.User;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.ResourceNotFoundException;
import com.eventpro.api.repository.AdministratorRepository;
import com.eventpro.api.repository.ClientRepository;
import com.eventpro.api.repository.ControlAgentRepository;
import com.eventpro.api.repository.OrganizerRepository;
import com.eventpro.api.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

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
        ensureEmailUnique(request.email());
        Organizer organizer = organizerRepository.save(Organizer.builder()
                .name(request.name())
                .email(request.email())
                .organizationName(request.organizationName())
                .build());
        return toResponse(organizer);
    }

    @Transactional
    public UserResponse createClient(CreateClientRequest request) {
        ensureEmailUnique(request.email());
        Client client = clientRepository.save(Client.builder()
                .name(request.name())
                .email(request.email())
                .phone(request.phone())
                .build());
        return toResponse(client);
    }

    @Transactional
    public UserResponse createAgent(CreateAgentRequest request) {
        ensureEmailUnique(request.email());
        ControlAgent agent = controlAgentRepository.save(ControlAgent.builder()
                .name(request.name())
                .email(request.email())
                .build());
        return toResponse(agent);
    }

    @Transactional
    public UserResponse createAdmin(CreateAdminRequest request) {
        ensureEmailUnique(request.email());
        Administrator admin = administratorRepository.save(Administrator.builder()
                .name(request.name())
                .email(request.email())
                .build());
        return toResponse(admin);
    }

    @Transactional(readOnly = true)
    public UserResponse getById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        return toResponse(user);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listAll() {
        return userRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    private void ensureEmailUnique(String email) {
        if (userRepository.existsByEmail(email)) {
            throw new BusinessConflictException("Email already registered: " + email);
        }
    }

    private UserResponse toResponse(User user) {
        if (user instanceof Organizer org) {
            return new UserResponse(org.getId(), org.getName(), org.getEmail(), "ORGANIZER", org.getOrganizationName(), null);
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

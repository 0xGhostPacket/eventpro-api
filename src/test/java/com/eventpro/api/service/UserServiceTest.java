package com.eventpro.api.service;

import com.eventpro.api.dto.CreateAgentRequest;
import com.eventpro.api.dto.CreateClientRequest;
import com.eventpro.api.dto.CreateOrganizerRequest;
import com.eventpro.api.dto.UpdateUserRequest;
import com.eventpro.api.dto.UserResponse;
import com.eventpro.api.entity.Client;
import com.eventpro.api.entity.ControlAgent;
import com.eventpro.api.entity.Organizer;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.InvalidRequestException;
import com.eventpro.api.exception.ResourceNotFoundException;
import com.eventpro.api.repository.AdministratorRepository;
import com.eventpro.api.repository.ClientRepository;
import com.eventpro.api.repository.ControlAgentRepository;
import com.eventpro.api.repository.OrganizerRepository;
import com.eventpro.api.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private OrganizerRepository organizerRepository;

    @Mock
    private ClientRepository clientRepository;

    @Mock
    private ControlAgentRepository controlAgentRepository;

    @Mock
    private AdministratorRepository administratorRepository;

    @InjectMocks
    private UserService userService;

    @Test
    void createClient_normalizesEmailAndReturnsClientResponse() {
        when(userRepository.existsByEmailIgnoreCase("sara@eventpro.ma")).thenReturn(false);
        when(clientRepository.save(any(Client.class))).thenAnswer(inv -> {
            Client c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });

        UserResponse response = userService.createClient(
                new CreateClientRequest("  Sara  ", "  SARA@eventpro.ma ", " +212600000000 ")
        );

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.name()).isEqualTo("Sara");
        assertThat(response.email()).isEqualTo("sara@eventpro.ma");
        assertThat(response.role()).isEqualTo("CLIENT");
        assertThat(response.phone()).isEqualTo("+212600000000");
    }

    @Test
    void createOrganizer_whenEmailExists_throwsBusinessConflict() {
        when(userRepository.existsByEmailIgnoreCase("org@eventpro.ma")).thenReturn(true);

        assertThatThrownBy(() -> userService.createOrganizer(
                new CreateOrganizerRequest("Org", "ORG@eventpro.ma", "Atlas Events")
        ))
                .isInstanceOf(BusinessConflictException.class)
                .hasMessageContaining("Email already registered");
    }

    @Test
    void createAgent_returnsAgentResponse() {
        when(userRepository.existsByEmailIgnoreCase("agent@eventpro.ma")).thenReturn(false);
        when(controlAgentRepository.save(any(ControlAgent.class))).thenAnswer(inv -> {
            ControlAgent a = inv.getArgument(0);
            a.setId(3L);
            return a;
        });

        UserResponse response = userService.createAgent(new CreateAgentRequest("Karim", "agent@eventpro.ma"));

        assertThat(response.id()).isEqualTo(3L);
        assertThat(response.role()).isEqualTo("AGENT");
    }

    @Test
    void listEndpoints_returnPagedResponses() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("name").ascending());
        Client client = Client.builder().id(1L).name("Sara").email("sara@eventpro.ma").phone("+2126").build();
        Organizer organizer = Organizer.builder().id(2L).name("Amina").email("amina@org.ma").organizationName("Atlas").build();
        ControlAgent agent = ControlAgent.builder().id(3L).name("Karim").email("karim@gate.ma").build();

        when(userRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(client, organizer, agent), pageable, 3));
        when(clientRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(client), pageable, 1));
        when(organizerRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(organizer), pageable, 1));
        when(controlAgentRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(agent), pageable, 1));

        Page<UserResponse> all = userService.listAll(pageable);
        Page<UserResponse> clients = userService.listClients(pageable);
        Page<UserResponse> organizers = userService.listOrganizers(pageable);
        Page<UserResponse> agents = userService.listAgents(pageable);

        assertThat(all.getTotalElements()).isEqualTo(3);
        assertThat(clients.getContent()).singleElement().extracting(UserResponse::role).isEqualTo("CLIENT");
        assertThat(organizers.getContent()).singleElement().extracting(UserResponse::role).isEqualTo("ORGANISATEUR");
        assertThat(agents.getContent()).singleElement().extracting(UserResponse::role).isEqualTo("AGENT");
    }

    @Test
    void update_organizer_updatesFields() {
        Organizer existing = Organizer.builder()
                .id(2L)
                .name("Old")
                .email("old@org.ma")
                .organizationName("Old Org")
                .build();

        when(userRepository.findById(2L)).thenReturn(Optional.of(existing));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot("new@org.ma", 2L)).thenReturn(false);
        when(userRepository.save(existing)).thenReturn(existing);

        UserResponse updated = userService.update(2L,
                new UpdateUserRequest("New Name", "NEW@org.ma", "New Org", null));

        assertThat(updated.name()).isEqualTo("New Name");
        assertThat(updated.email()).isEqualTo("new@org.ma");
        assertThat(updated.organizationName()).isEqualTo("New Org");
    }

    @Test
    void update_whenEmailBelongsToAnotherUser_throwsBusinessConflict() {
        Client existing = Client.builder().id(1L).name("Sara").email("sara@eventpro.ma").phone("+2126").build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot("taken@eventpro.ma", 1L)).thenReturn(true);

        assertThatThrownBy(() -> userService.update(1L,
                new UpdateUserRequest("Sara", "taken@eventpro.ma", null, "+2126")))
                .isInstanceOf(BusinessConflictException.class);
    }

    @Test
    void update_clientWithBlankPhone_throwsInvalidRequest() {
        Client existing = Client.builder().id(1L).name("Sara").email("sara@eventpro.ma").phone("+2126").build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot("sara@eventpro.ma", 1L)).thenReturn(false);

        assertThatThrownBy(() -> userService.update(1L,
                new UpdateUserRequest("Sara", "sara@eventpro.ma", null, "   ")))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void delete_existingUser_deletesAndFlushes() {
        Client existing = Client.builder().id(1L).name("Sara").email("sara@eventpro.ma").phone("+2126").build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(existing));

        userService.delete(1L);

        verify(userRepository).delete(existing);
        verify(userRepository).flush();
    }

    @Test
    void delete_missingUser_throwsResourceNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}

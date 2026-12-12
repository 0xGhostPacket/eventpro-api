package com.eventpro.api.controller;

import com.eventpro.api.dto.UserResponse;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.ResourceNotFoundException;
import com.eventpro.api.security.JwtService;
import com.eventpro.api.service.UserService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@AutoConfigureMockMvc(addFilters = false)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserService userService;

    @Test
    void createClientOrganizerAgent_returnCreated() throws Exception {
        when(userService.createClient(any()))
                .thenReturn(new UserResponse(1L, "Sara", "sara@eventpro.ma", "CLIENT", null, "+212600000001"));
        when(userService.createOrganizer(any()))
                .thenReturn(new UserResponse(2L, "Amina", "amina@org.ma", "ORGANISATEUR", "Atlas Events", null));
        when(userService.createAgent(any()))
                .thenReturn(new UserResponse(3L, "Karim", "karim@gate.ma", "AGENT", null, null));

        mockMvc.perform(post("/api/users/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Sara","email":"sara@eventpro.ma","phone":"+212600000001"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CLIENT"));

        mockMvc.perform(post("/api/users/organizers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Amina","email":"amina@org.ma","organizationName":"Atlas Events"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ORGANISATEUR"))
                .andExpect(jsonPath("$.organizationName").value("Atlas Events"));

        mockMvc.perform(post("/api/users/agents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Karim","email":"karim@gate.ma"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("AGENT"));
    }

    @Test
    void createClient_withDuplicateEmail_returnsConflict() throws Exception {
        when(userService.createClient(any()))
                .thenThrow(new BusinessConflictException("Email already registered: sara@eventpro.ma"));

        mockMvc.perform(post("/api/users/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Sara","email":"sara@eventpro.ma","phone":"+212600000001"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void getById_whenFoundAndNotFound() throws Exception {
        when(userService.getById(1L))
                .thenReturn(new UserResponse(1L, "Sara", "sara@eventpro.ma", "CLIENT", null, "+212600000001"));
        when(userService.getById(99L))
                .thenThrow(new ResourceNotFoundException("User not found with id: 99"));

        mockMvc.perform(get("/api/users/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));

        mockMvc.perform(get("/api/users/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void listAll_supportsPaginationAndSorting() throws Exception {
        Pageable pageable = PageRequest.of(1, 5, Sort.by(Sort.Direction.DESC, "name"));
        Page<UserResponse> page = new PageImpl<>(
                List.of(new UserResponse(1L, "Sara", "sara@eventpro.ma", "CLIENT", null, "+212600000001")),
                pageable,
                6
        );
        when(userService.listAll(any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/api/users?page=1&size=5&sort=name,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("sara@eventpro.ma"))
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(6));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(userService).listAll(captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(1);
        assertThat(captor.getValue().getPageSize()).isEqualTo(5);
        assertThat(captor.getValue().getSort().getOrderFor("name").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void listRoleEndpoints_returnPagedUsers() throws Exception {
        PageRequest pageable = PageRequest.of(0, 20);
        when(userService.listClients(any(Pageable.class))).thenReturn(new PageImpl<>(
                List.of(new UserResponse(1L, "Sara", "sara@eventpro.ma", "CLIENT", null, "+2126")), pageable, 1));
        when(userService.listOrganizers(any(Pageable.class))).thenReturn(new PageImpl<>(
                List.of(new UserResponse(2L, "Amina", "amina@org.ma", "ORGANISATEUR", "Atlas", null)), pageable, 1));
        when(userService.listAgents(any(Pageable.class))).thenReturn(new PageImpl<>(
                List.of(new UserResponse(3L, "Karim", "karim@gate.ma", "AGENT", null, null)), pageable, 1));

        mockMvc.perform(get("/api/users/clients"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].role").value("CLIENT"));

        mockMvc.perform(get("/api/users/organizers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].role").value("ORGANISATEUR"));

        mockMvc.perform(get("/api/users/agents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].role").value("AGENT"));
    }

    @Test
    void updateUser_returnsOkAndValidatesPayload() throws Exception {
        when(userService.update(eq(1L), any()))
                .thenReturn(new UserResponse(1L, "Sara Updated", "sara2@eventpro.ma", "CLIENT", null, "+212699999999"));

        mockMvc.perform(put("/api/users/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Sara Updated","email":"sara2@eventpro.ma","phone":"+212699999999"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sara Updated"))
                .andExpect(jsonPath("$.email").value("sara2@eventpro.ma"));

        mockMvc.perform(put("/api/users/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","email":"bad-email"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    @Test
    void deleteUser_returnsNoContentAndHandlesConflict() throws Exception {
        doNothing().when(userService).delete(1L);
        doThrow(new DataIntegrityViolationException("FK violation")).when(userService).delete(2L);

        mockMvc.perform(delete("/api/users/1"))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/users/2"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }
}

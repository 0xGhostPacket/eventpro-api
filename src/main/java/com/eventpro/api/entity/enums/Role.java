package com.eventpro.api.entity.enums;

import com.eventpro.api.entity.Administrator;
import com.eventpro.api.entity.Client;
import com.eventpro.api.entity.ControlAgent;
import com.eventpro.api.entity.Organizer;
import com.eventpro.api.entity.User;

public enum Role {
    CLIENT,
    ORGANISATEUR,
    AGENT,
    ADMIN;

    public String authority() {
        return "ROLE_" + name();
    }

    public static Role fromUser(User user) {
        if (user instanceof Organizer) {
            return ORGANISATEUR;
        }
        if (user instanceof Client) {
            return CLIENT;
        }
        if (user instanceof ControlAgent) {
            return AGENT;
        }
        if (user instanceof Administrator) {
            return ADMIN;
        }
        throw new IllegalArgumentException("Unsupported user subtype: " + user.getClass().getName());
    }
}

package net.bugleplanet.backend.dto;

import net.bugleplanet.backend.entity.Role;

// Both fields are optional: only what is sent is changed
public record AdminUserPatchRequest(
        Role role,
        Boolean enabled) {}

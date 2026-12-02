package com.addax.executor.security;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class AuthenticatedUser {
    private Integer id;
    private String username;
    private String role;
}

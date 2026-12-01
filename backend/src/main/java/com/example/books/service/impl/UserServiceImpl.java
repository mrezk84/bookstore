package com.example.books.service.impl;

import com.example.books.model.UserInfo;
import com.example.books.repository.UserRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;


@RequiredArgsConstructor
@Service
public class UserServiceImpl implements UserDetailsService {

    private final UserRepo repo;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        UserInfo user= repo.findByUsername(username);

        return User.builder()
                .username(user.getUsername())
                .username(user.getPassword())
                .roles(user.getRole())
                .build();
    }
}

package com.example.books.repository;

import com.example.books.model.UserInfo;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepo extends JpaRepository<UserInfo , Integer> {
    UserInfo findByUsername(String username);
}

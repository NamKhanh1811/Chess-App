package com.chess.controller;

import com.chess.dto.ChangePasswordRequest;
import com.chess.dto.UpdateProfileRequest;
import com.chess.exception.ApiException;
import org.springframework.http.HttpStatus;
import com.chess.model.User;
import com.chess.service.UserService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/user")
public class UserController {

    @Autowired
    private UserService userService;

    @PostMapping("/change-password")
    public Map<String, String> changePassword(Authentication auth, @Valid @RequestBody ChangePasswordRequest req) {
        userService.changePassword(auth.getName(), req.getOldPassword(), req.getNewPassword());
        return Map.of("message", "Đã đổi mật khẩu");
    }

    @GetMapping("/me")
    public ResponseEntity<?> getMyInfo(Authentication auth) {
        User user = userService.findByUsername(auth.getName());
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập đã hết hạn");
        }
        return ResponseEntity.ok(user);
    }

    @PutMapping("/me")
    public User updateMyInfo(Authentication auth, @Valid @RequestBody UpdateProfileRequest req) {
        return userService.updateProfile(auth.getName(), req);
    }
}

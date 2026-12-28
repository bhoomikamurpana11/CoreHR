package com.vinny.coreHr.exceptions;

import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String,String>> api(ApiException e) {
        return ResponseEntity.status(e.getStatus()).body(Map.of("body", e.getMessage()));
    }
    @ExceptionHandler({IllegalArgumentException.class, EmailNotValid.class})
    public ResponseEntity<Map<String,String>> invalid(RuntimeException e) {
        return ResponseEntity.badRequest().body(Map.of("body", e.getMessage()));
    }
    @ExceptionHandler({DuplicateKeyException.class, UserAlreadyExists.class})
    public ResponseEntity<Map<String,String>> duplicate() {
        return ResponseEntity.status(409).body(Map.of("body","This email or record already exists."));
    }
    @ExceptionHandler(org.springframework.mail.MailException.class)
    public ResponseEntity<Map<String,String>> mail() {
        return ResponseEntity.status(503).body(Map.of("body","Email could not be sent. Please try again."));
    }
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String,String>> size() {
        return ResponseEntity.status(413).body(Map.of("body","Maximum file size is 5 MB."));
    }
}

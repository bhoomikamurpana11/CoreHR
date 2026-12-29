package com.vinny.coreHr.dto;
import lombok.Getter;
import lombok.Setter;
@Getter @Setter
public class ChatRequestDTO {
    private String question;
    private boolean allowAI;
}

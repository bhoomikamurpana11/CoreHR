package com.vinny.coreHr.model;
import lombok.AllArgsConstructor;
import lombok.Getter;
@Getter @AllArgsConstructor
public class StoredFile {
    private String name,type;
    private byte[] data;
}

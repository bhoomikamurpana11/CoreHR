package com.vinny.coreHr.service;
import com.vinny.coreHr.model.StoredFile;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.Locale;

public final class FileValidation {
    private FileValidation(){}
    public static StoredFile validateFile(MultipartFile file,boolean pdfOnly)throws IOException{
        if(file.isEmpty()||file.getSize()>5*1024*1024)throw new IllegalArgumentException("File must be between 1 byte and 5 MB.");
        byte[] b=file.getBytes();String type=null;
        if(b.length>=5&&b[0]=='%'&&b[1]=='P'&&b[2]=='D'&&b[3]=='F'&&b[4]=='-')type="application/pdf";
        else if(!pdfOnly&&b.length>=8&&(b[0]&255)==137&&b[1]=='P'&&b[2]=='N'&&b[3]=='G'&&b[4]==13&&b[5]==10&&b[6]==26&&b[7]==10)type="image/png";
        else if(!pdfOnly&&b.length>=3&&(b[0]&255)==255&&(b[1]&255)==216&&(b[2]&255)==255)type="image/jpeg";
        if(type==null)throw new IllegalArgumentException(pdfOnly?"Upload a PDF.":"Upload a PDF, PNG or JPEG.");
        String name=file.getOriginalFilename()==null?"attachment":file.getOriginalFilename().replaceAll("[^a-zA-Z0-9._-]","_");
        if(name.length()>200)name=name.substring(0,200);
        String extension=type.equals("application/pdf")?".pdf":type.equals("image/png")?".png":".jpg";
        if(!name.toLowerCase(Locale.ROOT).endsWith(extension))name+=extension;
        return new StoredFile(name,type,b);
    }
}

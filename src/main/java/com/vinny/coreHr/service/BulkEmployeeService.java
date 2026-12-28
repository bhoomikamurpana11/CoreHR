package com.vinny.coreHr.service;

import com.vinny.coreHr.dto.*;
import com.vinny.coreHr.model.Employee;
import com.vinny.coreHr.repository.EmployeeRepository;
import com.vinny.coreHr.exceptions.*;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class BulkEmployeeService {
    private final EmployeeService service;
    private final EmployeeRepository repository;
    public BulkEmployeeService(EmployeeService service,EmployeeRepository repository){this.service=service;this.repository=repository;}
    // Quoted commas and doubled quotes supported; one employee per physical line.
    public static List<String> parseLine(String line){
        List<String> fields=new ArrayList<>();StringBuilder field=new StringBuilder();
        boolean quoted=false,closed=false;
        for(int i=0;i<line.length();i++){
            char c=line.charAt(i);
            if(quoted){
                if(c=='"'){
                    if(i+1<line.length()&&line.charAt(i+1)=='"'){field.append('"');i++;}
                    else {quoted=false;closed=true;}
                }else field.append(c);
            }else if(c==','){fields.add(field.toString().trim());field.setLength(0);closed=false;}
            else if(c=='"'&&field.length()==0&&!closed)quoted=true;
            else if(closed||c=='"')throw new IllegalArgumentException("Invalid CSV quoting.");
            else field.append(c);
        }
        if(quoted)throw new IllegalArgumentException("Unclosed CSV quote.");
        fields.add(field.toString().trim());return fields;
    }
    public BulkUploadResponseDTO upload(Employee actor,MultipartFile file)throws IOException{
        AuthService.requireAdmin(actor);
        if(file.isEmpty()||file.getSize()>1024*1024)throw new IllegalArgumentException("Upload a CSV file no larger than 1 MB.");
        List<String> lines=new ArrayList<>();
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(file.getInputStream(),StandardCharsets.UTF_8))){
            String header=reader.readLine();
            if(header==null||!header.replace("\uFEFF","").trim().equalsIgnoreCase("name,email,phone,department,designation,managerEmail,role"))
                throw new IllegalArgumentException("CSV header must be name,email,phone,department,designation,managerEmail,role");
            String line;while((line=reader.readLine())!=null){lines.add(line);if(lines.size()>500)throw new IllegalArgumentException("Maximum 500 rows per upload.");}
        }
        List<RowResult> rows=new ArrayList<>();int success=0;int row=1;
        for(String line:lines){
            row++;if(line.isBlank())continue;
            RowResult result=new RowResult();result.setRowNumber(row);
            try{
                List<String> f=parseLine(line);
                if(f.size()!=7)throw new IllegalArgumentException("Expected exactly 7 columns.");
                EmployeeRequestDTO dto=new EmployeeRequestDTO();
                dto.setName(f.get(0));dto.setEmail(f.get(1));result.setEmail(f.get(1));dto.setPhone(f.get(2));
                dto.setDepartment(f.get(3));dto.setDesignation(f.get(4));dto.setRole(f.get(6));
                if(!f.get(5).isBlank()){
                    Employee manager=repository.findByEmail(AuthService.validEmail(f.get(5)));
                    if(manager==null||manager.getCompanyId()!=actor.getCompanyId())throw new IllegalArgumentException("Manager email not found in your company. Place manager rows first.");
                    dto.setManagerId(manager.getId());
                }
                // Calling a separate Spring service gives each row its own transaction.
                result.setEmployeeId(service.create(actor,dto).getId());success++;
            } catch(ApiException|IllegalArgumentException|EmailNotValid e){result.setError(e.getMessage());}
            catch(org.springframework.dao.DuplicateKeyException e){result.setError("Duplicate email.");}
            catch(org.springframework.mail.MailException e){result.setError("Email failed; employee not created.");}
            catch(org.springframework.dao.DataAccessException e){result.setError("Database error; employee not created.");}
            rows.add(result);
        }
        BulkUploadResponseDTO response=new BulkUploadResponseDTO();
        response.setRows(rows);response.setTotalRows(rows.size());response.setSuccessCount(success);response.setFailedCount(rows.size()-success);return response;
    }
}

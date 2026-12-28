package com.vinny.coreHr.security;

import java.io.Serializable;

/** Identity placed in the server-side session only after successful login. */
public record CompanyPrincipal(int companyId, long credentialVersion) implements Serializable {}

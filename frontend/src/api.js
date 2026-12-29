const baseUrl = (import.meta.env?.VITE_API_BASE_URL || '').trim().replace(/\/+$/, '');

export class ApiError extends Error {
  constructor(message, status) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
  }
}

export async function registerCompany(company, fetcher) {
  if (!fetcher) {
    const result = await api('/auth/register', { method: 'POST', body: {
      name: company.name.trim(), email: company.email.trim(), adminName: company.adminName?.trim()
    }});
    return result.body;
  }
  let response;
  try {
    response = await fetcher(`${baseUrl}/api/auth/register`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify({ name: company.name.trim(), email: company.email.trim() }),
    });
  } catch {
    throw new ApiError('Unable to reach Hirearchy. Check that the backend is running and your connection is available.', 0);
  }

  let result;
  try {
    result = await response.json();
  } catch {
    result = null;
  }
  if (!response.ok) {
    const fallback = response.status >= 500
      ? 'Hirearchy is temporarily unavailable. Please try again later.'
      : 'Registration could not be completed. Please check your details and try again.';
    throw new ApiError(typeof result?.body === 'string' && result.body ? result.body : fallback, response.status);
  }
  if (typeof result?.body !== 'string' || !result.body.trim()) {
    throw new ApiError('The server returned an unexpected response. Confirm registration with the administrator before trying again.', response.status);
  }
  return result.body;
}

export function validateCompany(company) {
  const errors = {};
  if (!company.name.trim()) errors.name = 'Enter your company name.';
  else if (company.name.trim().length > 255) errors.name = 'Company name must be 255 characters or fewer.';
  if (!company.email.trim()) errors.email = 'Enter your work email.';
  else if (company.email.trim().length > 255 || !/^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/.test(company.email.trim()))
    errors.email = 'Enter a valid email address.';
  return errors;
}

// Session-based Spring Security API. Fetch a fresh CSRF token for every write;
// Spring rotates the token when login/logout changes the session.
export async function api(path, options = {}) {
  const method = options.method || 'GET';
  const headers = { Accept: 'application/json', ...options.headers };
  let body = options.body;
  try {
    if (!['GET', 'HEAD'].includes(method)) {
      const csrf = await fetch(`${baseUrl}/api/auth/csrf`, { credentials: 'include' });
      if (!csrf.ok) throw new ApiError('Could not establish a secure session.', csrf.status);
      const token = await csrf.json();
      headers[token.headerName] = token.token;
    }
    if (body && !(body instanceof FormData) && !(body instanceof URLSearchParams)) {
      headers['Content-Type'] = 'application/json';
      body = JSON.stringify(body);
    }
    const response = await fetch(`${baseUrl}/api${path}`, { method, headers, body, credentials: 'include' });
    if (!response.ok) {
      if (response.status === 401 && !path.startsWith('/auth/') && typeof window !== 'undefined') window.dispatchEvent(new Event('corehr-session-expired'));
      const result = await response.json().catch(() => null);
      throw new ApiError(result?.body || result?.detail || (response.status === 401 ? 'Please sign in again.' : 'Request could not be completed.'), response.status);
    }
    if (options.download) return response.blob();
    const content = await response.text();
    return content ? JSON.parse(content) : null;
  } catch (error) {
    if (error instanceof ApiError) throw error;
    throw new ApiError('Unable to reach Hirearchy or read the server response. Check the backend.', 0);
  }
}
export async function login(email, password) {
  await api('/auth/login', { method:'POST', body:new URLSearchParams({email:email.trim(),password}) });
  return api('/auth/me');
}
export async function downloadFile(path, filename) {
  const blob = await api(path, { download:true });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href=url; a.download=filename; a.click();
  setTimeout(()=>URL.revokeObjectURL(url),1000);
}

const API_BASE = (import.meta.env.VITE_API_URL || '').replace(/\/+$/, '');
const API_ROOT = `${API_BASE}/api`;

export async function api(path, options = {}) {
  const { responseType, ...fetchOptions } = options;
  const token = localStorage.getItem('hirecraft-token');
  const headers = { ...(fetchOptions.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }), ...fetchOptions.headers };
  if (token) headers.Authorization = `Bearer ${token}`;
  const response = await fetch(`${API_ROOT}${path}`, { ...fetchOptions, headers });
  if (response.status === 204) return null;
  const data = responseType === 'blob' && response.ok
    ? await response.blob()
    : await response.json().catch(() => null);
  if (!response.ok) {
    const message = data && typeof data.error === 'string'
      ? data.error
      : `Request failed (HTTP ${response.status}). Please try again.`;
    throw new Error(message);
  }
  return data;
}

export const send = (path, body, method = 'POST') => api(path, { method, body: JSON.stringify(body) });

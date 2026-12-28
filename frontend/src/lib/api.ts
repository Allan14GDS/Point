/** Cliente HTTP mínimo. Erros da API chegam como ProblemDetail (RFC 9457) com `code`. */
export class ApiError extends Error {
  constructor(
    public readonly status: number,
    public readonly code: string | undefined,
    message: string,
  ) {
    super(message);
  }
}

/** Status 0 = a requisição nem chegou ao servidor (offline, DNS, CORS). */
export const NETWORK_ERROR = "NETWORK_ERROR";

const BASE_URL = import.meta.env.VITE_API_URL ?? "";

export async function apiFetch<T>(path: string, init: RequestInit = {}, token?: string): Promise<T> {
  const headers = new Headers(init.headers);
  if (init.body) headers.set("Content-Type", "application/json");
  if (token) headers.set("Authorization", `Bearer ${token}`);

  let res: Response;
  try {
    res = await fetch(`${BASE_URL}${path}`, { ...init, headers });
  } catch {
    throw new ApiError(0, NETWORK_ERROR, "Não foi possível conectar ao servidor.");
  }
  if (!res.ok) {
    const problem = await res.json().catch(() => ({}));
    throw new ApiError(res.status, problem.code, problem.detail ?? res.statusText);
  }
  return res.status === 204 ? (undefined as T) : res.json();
}

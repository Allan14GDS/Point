export type UserRole = "USER" | "ESTABLISHMENT_OWNER" | "ADMIN";

export interface User {
  id: string;
  name: string;
  username: string;
  email: string;
  role: UserRole;
  instagramHandle: string | null;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: "Bearer";
  expiresAt: string;
  user: User;
}

export interface RegisterInput {
  name: string;
  username: string;
  email: string;
  password: string;
}

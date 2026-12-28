export interface ChatAuthor {
  id: string;
  name: string;
  username: string;
}

export interface ChatMessage {
  id: number;
  /** Nulo quando a conta do autor foi excluída (LGPD). */
  author: ChatAuthor | null;
  content: string;
  createdAt: string;
}

/** Mais recente primeiro. `nextCursor` = id da mais antiga da página; nulo quando não há anteriores. */
export interface ChatMessagePage {
  operationalDate: string;
  items: ChatMessage[];
  nextCursor: string | null;
}

export const MAX_MESSAGE_LENGTH = 1000;

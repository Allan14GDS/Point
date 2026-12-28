import { AnimatePresence, motion } from "framer-motion";
import { CircleAlert } from "lucide-react";

export function FormAlert({ message }: { message: string | null }) {
  return (
    <AnimatePresence initial={false}>
      {message && (
        <motion.div
          role="alert"
          initial={{ opacity: 0, y: -6 }}
          animate={{ opacity: 1, y: 0 }}
          exit={{ opacity: 0, y: -6 }}
          className="mb-5 flex items-start gap-2.5 rounded-2xl bg-danger-bg px-4 py-3 text-sm font-medium text-danger ring-1 ring-danger/20"
        >
          <CircleAlert size={18} strokeWidth={1.8} aria-hidden className="mt-px shrink-0" />
          <span>{message}</span>
        </motion.div>
      )}
    </AnimatePresence>
  );
}

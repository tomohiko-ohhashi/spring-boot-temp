import { NotificationsView } from "@/components/notifications/notifications-view";
import { titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.shell.notifications);

export default function NotificationsPage() {
  return <NotificationsView />;
}

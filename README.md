# BubbleTalk - Classic Web Chat Application (DataArt IT Camp 2026) 💬

BubbleTalk is a classic web-based chat platform developed as a project from the first workshop of the **DataArt IT Camp 2026**. The application is designed to be a robust, scalable, and user-friendly solution for real-time communication.

## 🚀 Quick Start with Docker
The project is fully containerized and can be started with a single command:

1.  Make sure you have **Docker** and **Docker Compose** installed.
2.  Navigate to the root directory of the project.
3.  Run the following command:
    ```bash
    docker compose up --build
    ```
4.  Open your browser and go to: `http://localhost:8080`

## ✨ Core Features Implemented

### User Accounts & Presence
* **Authentication:** Registration and login using unique username and email.
* **Persistent Login:** Login state persists across browser close/reopen.
* **Presence System:** Real-time Online, AFK (1 min inactivity), and Offline statuses.
* **Active Sessions:** View and manage active browser sessions with logout capability.
* **Account Management:** Password change and full account deletion (cascades to owned rooms).

### Messaging & Communication
* **Rooms:** Create Public (searchable via catalog) or Private (invite-only) rooms.
* **Personal Dialogs:** 1-to-1 messaging between confirmed friends.
* **Rich Messaging:** Support for multiline text, emojis, message replies, and editing.
* **History:** Persistent message history with infinite scroll for older messages.
* **User-to-User Ban:** Banning a user terminates friendship and freezes personal chat history as read-only.

### File Sharing & Security
* **Attachments:** Share images and arbitrary files (max 20MB for files, 3MB for images).
* **Access Control:** Files are only accessible to authorized room members/participants.
* **Persistence:** Files remain stored even if the uploader leaves the room, unless the room is deleted.

### Administration & Moderation
* **Admin Tools:** Room admins can ban/remove members, delete messages, and manage other admins.
* **Banned List:** View the list of banned users and see who performed the ban.
* **Room Deletion:** Owners can permanently delete rooms, including all associated messages and files.

## 🛠️ Tech Stack
* **Backend:** Java 17, Spring Boot (Web, Data JPA, WebSocket/STOMP, Security)
* **Database:** PostgreSQL 
* **Frontend:** Vanilla JavaScript, Bootstrap 5, HTML5, CSS3
* **Containerization:** Docker 
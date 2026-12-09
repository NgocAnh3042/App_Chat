package com.example.social_network_application.Server.Controller;

import com.example.social_network_application.Server.Model.Client;
import com.example.social_network_application.Server.Model.MessageRepository;
import com.example.social_network_application.Util.Protocol;

import java.io.DataOutputStream;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ClientController {
    private final List<Client> clients;

    public ClientController(List<Client> clients) {
        this.clients = clients;
    }

    public void addClient(Client client) {
        synchronized (clients) {
            clients.removeIf(c -> c.getSocket() != null && c.getSocket().isClosed());
            clients.add(client);
        }
        notifyFriendsOnlineStatus(client, true);
        broadcastClientList();
    }

    public void removeClient(Client client) {
        synchronized (clients) {
            clients.remove(client);
        }
        notifyFriendsOnlineStatus(client, false);
        broadcastClientList();
    }

    private void notifyFriendsOnlineStatus(Client client, boolean isOnline) {
        try {
            List<Client> friends = MessageRepository.getFriends(client.getId());
            for (Client friend : friends) {
                Client friendClient = findClientById(friend.getId());
                if (friendClient != null) {
                    try {
                        synchronized (friendClient.getSendLock()) {
                            DataOutputStream out = friendClient.getOutputStream();
                            out.writeUTF(Protocol.FRIEND_STATUS);
                            out.writeUTF(client.getId());
                            out.writeBoolean(isOnline);
                            out.flush();
                        }
                    } catch (IOException e) {
                        System.err.println("[MÁY CHỦ] Lỗi thông báo trạng thái bạn bè: " + e.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void sendClientList(Client client, String requesterId) {
        try {
            synchronized (client.getSendLock()) {
                DataOutputStream output = client.getOutputStream();
                output.writeUTF(Protocol.CLIENT_LIST);
                output.writeUTF(getClientListString(requesterId));
                output.flush();
            }
        } catch (IOException e) {
            System.out.println("[MÁY CHỦ] Lỗi gửi danh sách client: " + e.getMessage());
        }
    }

    public void broadcastClientList() {
        List<Client> snapshot;
        synchronized (clients) {
            snapshot = new ArrayList<>(clients);
        }
        for (Client c : snapshot) {
            sendClientList(c, c.getId());
        }
    }

    private String getClientListString(String requesterId) {
        StringBuilder clientList = new StringBuilder();
        synchronized (clients) {
            for (Client c : clients) {
                if (!c.getId().equals(requesterId)) {
                    clientList.append(c.getId()).append(":").append(c.getUsername()).append(",");
                }
            }
        }
        return clientList.length() > 0 ? clientList.substring(0, clientList.length() - 1) : "";
    }

    public void addFriendRequest(String userId, String targetId) {
        try {
            MessageRepository.addFriendRequest(userId, targetId);
            String senderName = resolveUsername(userId);
            String senderAvatar = resolveAvatarUrl(userId);
            Client targetClient = findClientById(targetId);
            if (targetClient != null) {
                synchronized (targetClient.getSendLock()) {
                    DataOutputStream targetOut = targetClient.getOutputStream();
                    targetOut.writeUTF(Protocol.NEW_FRIEND_REQUEST);
                    targetOut.writeUTF(userId);
                    targetOut.writeUTF(senderName);
                    targetOut.writeUTF(senderAvatar);
                    targetOut.flush();
                }
                sendSuggestedFriends(targetClient);
            }
            Client senderClient = findClientById(userId);
            if (senderClient != null) {
                sendSuggestedFriends(senderClient);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void acceptFriendRequest(String userId, String requesterId) {
        try {
            MessageRepository.acceptFriendRequest(userId, requesterId);
            notifyFriendStatusChange(userId, requesterId, Protocol.FRIEND_ACCEPTED);
            Client user = findClientById(userId);
            Client requester = findClientById(requesterId);
            if (user != null) {
                sendFriendList(user);
                sendSuggestedFriends(user);
            }
            if (requester != null) {
                sendFriendList(requester);
                sendSuggestedFriends(requester);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void rejectFriendRequest(String userId, String requesterId) {
        try {
            MessageRepository.rejectFriendRequest(userId, requesterId);
            Client user = findClientById(userId);
            Client requester = findClientById(requesterId);
            if (user != null) sendSuggestedFriends(user);
            if (requester != null) sendSuggestedFriends(requester);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void sendFriendRequests(Client client) {
        try {
            List<Client> requests = MessageRepository.getFriendRequests(client.getId());
            synchronized (client.getSendLock()) {
                DataOutputStream out = client.getOutputStream();
                out.writeUTF(Protocol.FRIEND_REQUESTS);
                out.writeInt(requests.size());
                for (Client req : requests) {
                    out.writeUTF(req.getId());
                    out.writeUTF(req.getUsername());
                    out.writeUTF(req.getAvatarUrl());
                }
                out.flush();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void sendFriendList(Client client) {
        try {
            List<Client> friends = MessageRepository.getFriends(client.getId());
            synchronized (client.getSendLock()) {
                DataOutputStream out = client.getOutputStream();
                out.writeUTF(Protocol.FRIEND_LIST);
                out.writeInt(friends.size());
                for (Client friend : friends) {
                    out.writeUTF(friend.getId());
                    out.writeUTF(friend.getUsername());
                    out.writeUTF(friend.getAvatarUrl());
                    boolean isOnline = findClientById(friend.getId()) != null;
                    out.writeBoolean(isOnline);
                }
                out.flush();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void searchUsers(Client client, String query) {
        try {
            List<Client> results = MessageRepository.searchUsers(query, client.getId());
            synchronized (client.getSendLock()) {
                DataOutputStream out = client.getOutputStream();
                out.writeUTF(Protocol.SEARCH_RESULTS);
                out.writeInt(results.size());
                for (Client user : results) {
                    out.writeUTF(user.getId());
                    out.writeUTF(user.getUsername());
                    out.writeUTF(user.getAvatarUrl());
                }
                out.flush();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void sendSuggestedFriends(Client client) {
        try {
            List<Client> suggestions = MessageRepository.getSuggestedFriends(client.getId());
            synchronized (client.getSendLock()) {
                DataOutputStream out = client.getOutputStream();
                out.writeUTF(Protocol.SUGGESTED_FRIENDS);
                out.writeInt(suggestions.size());
                for (Client user : suggestions) {
                    out.writeUTF(user.getId());
                    out.writeUTF(user.getUsername());
                    out.writeUTF(user.getAvatarUrl());
                }
                out.flush();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private String resolveAvatarUrl(String userId) {
        try {
            return MessageRepository.getAvatarUrlById(userId);
        } catch (SQLException e) {
            e.printStackTrace();
            return "";
        }
    }

    private String resolveUsername(String userId) {
        Client online = findClientById(userId);
        if (online != null && online.getUsername() != null) {
            return online.getUsername();
        }
        try {
            return MessageRepository.getUsernameById(userId);
        } catch (SQLException e) {
            e.printStackTrace();
            return "";
        }
    }

    private void notifyFriendStatusChange(String userId, String friendId, String type) {
        Client user = findClientById(userId);
        Client friend = findClientById(friendId);
        if (user != null) {
            String friendName = resolveUsername(friendId);
            try {
                synchronized (user.getSendLock()) {
                    DataOutputStream out = user.getOutputStream();
                    out.writeUTF(type);
                    out.writeUTF(friendId);
                    out.writeUTF(friendName);
                    out.flush();
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        if (friend != null) {
            String userName = resolveUsername(userId);
            try {
                synchronized (friend.getSendLock()) {
                    DataOutputStream out = friend.getOutputStream();
                    out.writeUTF(type);
                    out.writeUTF(userId);
                    out.writeUTF(userName);
                    out.flush();
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private Client findClientById(String id) {
        synchronized (clients) {
            for (Client client : clients) {
                if (client.getId().equals(id)) return client;
            }
        }
        return null;
    }

    public void removeFriend(String userId, String friendId) {
        try {
            MessageRepository.removeFriend(userId, friendId);
            notifyFriendStatusChange(userId, friendId, Protocol.FRIEND_REMOVED);
            Client user = findClientById(userId);
            Client friend = findClientById(friendId);
            if (user != null) {
                sendFriendList(user);
                sendSuggestedFriends(user);
            }
            if (friend != null) {
                sendFriendList(friend);
                sendSuggestedFriends(friend);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}

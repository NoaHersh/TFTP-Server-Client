package bgu.spl.net.srv;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;

// Class to hold the user's information
class User 
{
    public String username;
    public ConnectionHandler handler;
    public boolean isLoggedIn;

    public User(ConnectionHandler handler) {
        this.username = "";
        this.handler = handler;
        this.isLoggedIn = false;
    }

    public void userLoggedIn(String username) {
        this.isLoggedIn = true;
        this.username = username;
    }
}


public class ConnectionsImpl<T> implements Connections<T>{
    private ConcurrentHashMap<Integer, User> ids_login = new ConcurrentHashMap<>();

    @Override
    public boolean send(int connectionId, T msg) {
        User user = ids_login.get(connectionId);
        if (user == null)
            return false;
        user.handler.trySend(msg);
        return true;
    }

    public void broadcast(T msg) {
        for (Integer userId : ids_login.keySet()) 
        {
            if (ids_login.get(userId).isLoggedIn)
                send(userId, msg);
        }
    }

    @Override
    public void connect(int connectionId, ConnectionHandler<T> handler)
    {
        ids_login.put(connectionId, new User(handler));
    }

    @Override
    public void disconnect(int connectionId) {
        User user = ids_login.get(connectionId);
        ConnectionHandler handler = user.handler;
        ids_login.remove((Integer)connectionId);
        try {
            handler.close();
        } catch (IOException e) {}
    }

    public boolean isLoggedIn(int connectionId) {
        User user = ids_login.get(connectionId);
        return user != null && user.isLoggedIn;
    }

    public void userLoggedIn(int connectionId, String username) {
        User user = ids_login.get(connectionId);
        if (user == null)
            return;
        user.username = username;
        user.isLoggedIn = true;
    }

    public String getName(int connectionId) {
        return ids_login.get(connectionId).username;
    }

    public boolean isNameExists(String name) {
        for (User user : ids_login.values()) {
            if (user.username.equals(name)) {
                return true;
            }
        }
        return false;
    }
}
package com.library.dao;

import com.library.exception.LibraryException;
import com.library.model.Notification;
import java.util.List;

public interface NotificationDAO {

    void add(int memberId, String message) throws LibraryException;

    List<Notification> findByMember(int memberId) throws LibraryException;

    int countUnread(int memberId) throws LibraryException;

    void markAllRead(int memberId) throws LibraryException;

    boolean exists(int memberId, String message) throws LibraryException;
}

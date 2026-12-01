package com.leaflens.app.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

@Dao
public interface UserDao {

    /**
     * save new user
     * return new row id
     * ABORT = if email already exist (unique index)
     */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    long insert (User user);

    /**
     * save change to existing user (match is)
     * eg new pass, failed login, lock time
     */
    @Update
    void update(User user);

    /**
     *
     * find user by email, return null if no account has this email
     * used by login, create acc (duplicate check & forgot pass
     */
    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    User findByEmail(String email);

    /**
     * find user by id
     * use to load logged in user details
     */
    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    User findById(int id);
}

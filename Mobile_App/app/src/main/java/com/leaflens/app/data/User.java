//date: 23_11_2026

package com.leaflens.app.data;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "users",
        indices = {@Index(value = {"email"}, unique = true)}
)
public class User {

    //sign in method constant
    public static final String PROVIDER_LOCAL = "LOCAL"; //email+pass
    public static final String PROVIDER_GOOGLE = "GOOGLE"; //sign in w google

    @PrimaryKey(autoGenerate = true)
    private int id;

    @NonNull
    @ColumnInfo(name = "full_name")
    private String fullName = "";

    @NonNull
    @ColumnInfo(name = "email")
    private String email = "";
    //pass never stored as plain text, only hash + salt
    //null for google acc > ggl handle their pass
    @ColumnInfo(name = "password_hash")
    private String passwordHash;

    @ColumnInfo(name = "password_salt")
    private String passwordSalt;

    //used for forgot password > offline recovery
    @ColumnInfo(name = "security_question")
    private String securityQuestion;

    @ColumnInfo(name = "security_answer_hash")
    private String securityAnswerHash;

    @ColumnInfo(name = "security_answer_salt")
    private String securityAnswerSalt;

    @NonNull
    @ColumnInfo(name = "auth_provider")
    private String authProvider = PROVIDER_LOCAL;

    //Brute force protection
    @ColumnInfo(name = "failed_attempts")
    private int failedAttempts = 0;

    @ColumnInfo(name = "lock_until")
    private long lockUntil = 0; //time in millisecond

    @ColumnInfo(name = "created_at")
    private long createdAt = System.currentTimeMillis();

    //-------getter & setters-------

    public int getId(){
        return id;
    }
    public void setId(int id){
        this.id = id;
    }

    @NonNull
    public String getFullName(){
        return fullName;
    }
    public void setFullName(@NonNull String fullName){
        this.fullName = fullName;
    }

    @NonNull
    //email
    public String getEmail(){
        return email;
    }
    public void setEmail(@NonNull String email){
        this.email = email;
    }

    //password
    public String getPasswordHash(){
        return passwordHash;
    }
    public void setPasswordHash(String passwordHash){
        this.passwordHash = passwordHash;
    }

    public String getPasswordSalt(){
        return passwordSalt;
    }
    public void setPasswordSalt(String passwordSalt){
        this.passwordSalt = passwordSalt;
    }

    //security question
    public String getSecurityQuestion(){
        return securityQuestion;
    }
    public void setSecurityQuestion(String securityQuestion){
        this.securityQuestion = securityQuestion;
    }

    public String getSecurityAnswerHash(){
        return securityAnswerHash;
    }
    public void setSecurityAnswerHash(String securityAnswerHash){
        this.securityAnswerHash = securityAnswerHash;
    }

    public String getSecurityAnswerSalt(){
        return securityAnswerSalt;
    }
    public void setSecurityAnswerSalt(String securityAnswerSalt){
        this.securityAnswerSalt = securityAnswerSalt;
    }

    @NonNull
    //authentication
    //Whether the account is LOCAL (email and password) or GOOGLE.
    // This lets one table hold both kinds of user.
    public String getAuthProvider(){
        return authProvider;
    }
    public void setAuthProvider(@NonNull String authProvider){
        this.authProvider = authProvider;
    }

    //failed attempts
    //After several wrong passwords in a row, the account is locked
    // until the time stored in lockUntil
    public int getFailedAttempts(){
        return failedAttempts;
    }
    public void setFailedAttempts(int failedAttempts){
        this.failedAttempts = failedAttempts;
    }

    public long getLockUntil(){
        return lockUntil;
    }
    public void setLockUntil(long lockUntil){
        this.lockUntil = lockUntil;
    }

    public long getCreatedAt(){
        return createdAt;
    }
    public void setCreatedAt(long createdAt){
        this.createdAt = createdAt;
    }



}

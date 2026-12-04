package com.example.workspacev3.api;

/** In-memory coursework session, no stored credentials or server token.
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class RemoteSession {
    private static volatile RemoteSession current;
    public final String studentId;
    public final CourseworkApi.Account account;
    private RemoteSession(String studentId,CourseworkApi.Account account){this.studentId=studentId;this.account=account;}
    public static RemoteSession start(String studentId,CourseworkApi.Account account){RemoteSession value=new RemoteSession(studentId,account);current=value;return value;}
    public static RemoteSession current(){return current;}
    public static void clear(){current=null;}
    public boolean active(){return current==this;}
    public CourseworkApi api(){return new CourseworkApi(studentId);}
    public void requireActive(){if(!active()) throw new IllegalStateException("Session ended. Sign in again.");}
    public void requireManager(){requireActive();if(!account.isManager()) throw new IllegalStateException("Manager access required.");}
}

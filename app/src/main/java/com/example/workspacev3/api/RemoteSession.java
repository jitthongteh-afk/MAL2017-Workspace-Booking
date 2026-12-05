package com.example.workspacev3.api;

/** In-memory coursework session, no stored credentials or server token.
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class RemoteSession {
    private static volatile RemoteSession current;
    public final String studentId;
    public final CourseworkApi.Account account;
    public final CourseworkApi.Environment environment;
    private RemoteSession(String studentId,CourseworkApi.Account account,CourseworkApi.Environment environment){this.studentId=studentId;this.account=account;this.environment=environment;}
    public static RemoteSession start(String studentId,CourseworkApi.Account account,CourseworkApi.Environment environment){RemoteSession value=new RemoteSession(studentId,account,environment);current=value;return value;}
    public static RemoteSession current(){return current;}
    public static void clear(){current=null;}
    public boolean active(){return current==this;}
    public CourseworkApi api(){return new CourseworkApi(studentId,environment);}
    public void requireActive(){if(!active()) throw new IllegalStateException("Session ended. Sign in again.");}
    public void requireManager(){requireActive();if(!account.isManager()) throw new IllegalStateException("Manager access required.");}
}

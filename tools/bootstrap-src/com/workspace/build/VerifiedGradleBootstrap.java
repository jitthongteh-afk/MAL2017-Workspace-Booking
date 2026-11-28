package com.workspace.build;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Transparent first-run launcher. Downloads only the pinned official Gradle 8.9 wrapper. */
public final class VerifiedGradleBootstrap {
    private static final String URL = "https://raw.githubusercontent.com/gradle/gradle/v8.9.0/gradle/wrapper/gradle-wrapper.jar";
    private static final String SHA = "498495120a03b9a6ab5d155f5de3c8f0d986a449153702fb80fc80e134484f17";
    private static String sha(Path file) throws Exception {
        MessageDigest d=MessageDigest.getInstance("SHA-256");
        try(InputStream in=Files.newInputStream(file)){ byte[] b=new byte[8192]; int n; while((n=in.read(b))!=-1)d.update(b,0,n); }
        StringBuilder s=new StringBuilder(); for(byte b:d.digest())s.append(String.format(Locale.ROOT,"%02x",b&255)); return s.toString();
    }
    private static boolean verified(Path path) throws Exception {return Files.isRegularFile(path)&&SHA.equals(sha(path));}
    public static void main(String[] args) throws Exception {
        int version=Runtime.version().feature();
        if(version<17||version>22){System.err.println("Gradle 8.9 requires a compatible JVM. Select JDK 17 (recommended) or 21 in Android Studio / JAVA_HOME.");System.exit(2);}
        Path self=Paths.get(VerifiedGradleBootstrap.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Path dir=self.getParent();
        Path official=dir.resolve("gradle-wrapper-runtime.jar");
        if(!verified(official)){
            Path part=Files.createTempFile(dir,"gradle-wrapper-",".download");
            try {
                System.out.println("Fetching official Gradle 8.9 wrapper (SHA-256 verified)...");
                URLConnection conn=new URI(URL).toURL().openConnection(); conn.setConnectTimeout(30000);conn.setReadTimeout(60000);
                try(InputStream in=conn.getInputStream();OutputStream out=Files.newOutputStream(part)){
                    byte[] b=new byte[8192];int n;long total=0;while((n=in.read(b))!=-1){total+=n;if(total>2_000_000)throw new IOException("Unexpected wrapper file size");out.write(b,0,n);}
                }
                if(!verified(part))throw new IOException("Official Gradle wrapper checksum mismatch; refusing to run.");
                Files.move(part,official,StandardCopyOption.REPLACE_EXISTING);
            }finally{Files.deleteIfExists(part);}
        }
        Files.copy(dir.resolve("gradle-wrapper.properties"),dir.resolve("gradle-wrapper-runtime.properties"),StandardCopyOption.REPLACE_EXISTING);
        String exe=System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win")?"java.exe":"java";
        List<String> command=new ArrayList<>();command.add(Paths.get(System.getProperty("java.home"),"bin",exe).toString());
        command.add("-classpath");command.add(official.toString());command.add("org.gradle.wrapper.GradleWrapperMain");command.addAll(Arrays.asList(args));
        System.exit(new ProcessBuilder(command).inheritIO().start().waitFor());
    }
}

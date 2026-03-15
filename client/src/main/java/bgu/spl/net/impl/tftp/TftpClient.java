package bgu.spl.net.impl.tftp;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.util.Scanner;

public class TftpClient {
    public static void main(String[] args) 
    {
        Scanner scanner = new Scanner(System.in);
        try (Socket sock = new Socket("localhost", 7777);
            BufferedInputStream in = new BufferedInputStream(sock.getInputStream());
            BufferedOutputStream out = new BufferedOutputStream(sock.getOutputStream()))
                {
                    CurrentClientReq currentReq = new CurrentClientReq();
                    TftpProtocol protocol = new TftpProtocol(currentReq);
                    TftpEncoderDecoder encdec = new TftpEncoderDecoder(currentReq);
                    
                    // Thread to send messages to the server
                    Thread keyboardThread = new Thread(() -> {
                        while (!protocol.shouldTerminate() && !currentReq.shouldTerminate()) {
                            if (currentReq.getOpCode() != 10)
                            {
                                String line = scanner.nextLine();
                                byte[] bytes = encdec.encode(line.getBytes());
                                if (bytes != null) {
                                    try {
                                        out.write(bytes);
                                        out.flush();
                                    } catch (IOException e) {}
                                }
                            }
                        }
                    });

                    // Thread to listen to messages from the server
                    Thread listeningThread = new Thread(() -> {
                        int read;
                        try {
                        while ((!protocol.shouldTerminate() && (read = in.read()) >= 0) && !currentReq.shouldTerminate()) {
                            byte[] bytes = new byte[1 << 10];
                                bytes = encdec.decodeNextByte((byte) read);
                                if (bytes != null) {
                                    byte [] answer = protocol.process(bytes);
                                    if (answer != null)
                                    {
                                        out.write(answer);
                                        out.flush();
                                    }
                                }
                        }
                        } catch (IOException e) {}
                    });
                    listeningThread.start();
                    keyboardThread.start();
                    keyboardThread.join();
                    listeningThread.join();
        } 
        catch (Exception e) {}
        scanner.close();
    }
}

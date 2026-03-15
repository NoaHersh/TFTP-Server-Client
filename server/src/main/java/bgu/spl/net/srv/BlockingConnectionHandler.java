package bgu.spl.net.srv;

import bgu.spl.net.api.BidiMessagingProtocol;
import bgu.spl.net.api.MessageEncoderDecoder;
import bgu.spl.net.api.MessagingProtocol;
import bgu.spl.net.impl.tftp.TftpProtocol;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Semaphore;

public class BlockingConnectionHandler<T> implements Runnable, ConnectionHandler<T> {

    private final BidiMessagingProtocol protocol;
    private final MessageEncoderDecoder<T> encdec;
    private final Socket sock;
    private BufferedInputStream in;
    private BufferedOutputStream out;
    private volatile boolean connected = true;

    private Semaphore semaphore = new Semaphore(1, true);
    private ConcurrentLinkedQueue<T> tasksToDo = new ConcurrentLinkedQueue<>();

    public BlockingConnectionHandler(Socket sock, MessageEncoderDecoder<T> reader, BidiMessagingProtocol protocol) {
        this.sock = sock;
        this.encdec = reader;
        this.protocol = protocol;
    }

    @Override
    public void run() {
        try (Socket sock = this.sock) { //just for automatic closing
            int read = -1;

            in = new BufferedInputStream(sock.getInputStream());
            out = new BufferedOutputStream(sock.getOutputStream());

            while (!tasksToDo.isEmpty() || (!protocol.shouldTerminate() && connected && (read = in.read()) >= 0)) {
                while(!tasksToDo.isEmpty()){
                    T msg = tasksToDo.poll();
                    send(msg);
                }
                if(read >= 0 && connected){
                    T nextMessage = encdec.decodeNextByte((byte) read);
                    if (nextMessage != null) {
                        protocol.process((byte[])nextMessage);
                    } 
                }
                
            }

        } catch (IOException ex) {
            ex.printStackTrace();
        }

    }

    @Override
    public void close() throws IOException {
        connected = false;
        sock.close();
    }

    public BidiMessagingProtocol getProtocol() {
        return protocol;
    }

    @Override
    public void send(T msg) {
        //IMPLEMENT IF NEEDED
        if (msg != null) {
            try{
                semaphore.acquire();
                out.write(encdec.encode(msg));
                out.flush();
                semaphore.release();
            } catch (IOException | InterruptedException ignored) {}
        }
    }

    public void trySend(T msg) {
        if (msg != null) {
            try{
                if(semaphore.tryAcquire()){
                    out.write(encdec.encode(msg));
                    out.flush();
                    semaphore.release();
                }
                else{
                    tasksToDo.add(msg);
                }

            } catch (IOException ignored) {}
        }
    }
}

package bgu.spl.net.impl.tftp;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import bgu.spl.net.api.MessageEncoderDecoder;

public class TftpEncoderDecoder implements MessageEncoderDecoder<byte[]>{
    private byte[] bytes = new byte[1 << 10];
    private int len = 0;
    private short opCode = 0;
    short packetSize;
    CurrentClientReq currentReq;
    private String pathToClient;

    public TftpEncoderDecoder(CurrentClientReq currentReq) {
        this.currentReq = currentReq;
        pathToClient = "./";//System.getProperty("user.dir") + "/client";
    }

    @Override
    public byte[] decodeNextByte(byte nextByte) {
        pushByte(nextByte);
        if(len==2) {   
            opCode = getShort(Arrays.copyOfRange(bytes, 0, 2));
            if (opCode == 6 || opCode == 10) //dir or disc
            {
                return bytes;
            }
        }
        else if(len >= 2 && opCode != 3 && opCode != 4) //if opCode is 1\2\7\8
        {     
            if(nextByte=='\0') //end mark
            {
                if (opCode == 1 || opCode == 2) //RRQ or WRQ
                    currentReq.setFileName(new String(Arrays.copyOfRange(bytes, 2, len - 1), StandardCharsets.UTF_8));
                return popBytes();
            }
        }   else if(opCode == 3) //data
            {
                if(len == 4) //op code + packet size
                {
                    packetSize = getShort(Arrays.copyOfRange(bytes, 2, 4));
                }    
                if(len == (6 + packetSize)) //op code + packet size + block number + data
                {
                    return popBytes();
                }
                 
            }   
            else if(opCode == 4) //ack
            {
                if(len==4) //block number
                {
                    return popBytes();
                }
            }
            else if (opCode == 5) //ERROR
            {
                if (len >= 4 && nextByte == '\0') //op code + error code
                {
                    return popBytes();
                }
            }
        return null;  
    }

    private byte[] popBytes() {
        byte[] result = Arrays.copyOfRange(bytes,0, len);
        len = 0;
        return result;
    }

    private short getShort(byte[] opBytes) {
        return (short) ((short)(opBytes[0] &0xFF) << 8 | (short) (opBytes[1] &0xFF));
    }

    private void pushByte(byte nextByte) {
        if (len >= bytes.length) {
            bytes = Arrays.copyOf(bytes, len * 2);
        }

        bytes[len++] = nextByte;
    }
    
    @Override
    public byte[] encode(byte[] message) {
        String s = new String(message,0,message.length,StandardCharsets.UTF_8);
        String[] str = s.split(" ", 2);
        if(str[0].equals("LOGRQ")){
            byte[] bytes;
            if (str.length > 1)
                bytes = new byte[2 + str[1].length() + 1];
            else
            bytes = new byte[2 + 1];
            bytes[0] = 0;
            bytes[1] = 7;
            if (str.length > 1)
            {
                System.arraycopy(str[1].getBytes(), 0, bytes, 2, str[1].length());
                bytes[2 + str[1].length()] = 0;
            }
            else
                bytes[2] = 0;
            currentReq.setOpCode((short)7);
            return bytes;
        }
        else if(str[0].equals("DELRQ")){
            byte[] bytes = new byte[2 + str[1].length() + 1];
            bytes[0] = 0;
            bytes[1] = 8;
            System.arraycopy(str[1].getBytes(), 0, bytes, 2, str[1].length());
            bytes[2 + str[1].length()] = 0;
            currentReq.setOpCode((short)8);
            return bytes;
        }
        else if(str[0].equals("DISC")){
            if (currentReq.isLoggedIn())
            {
                byte[] bytes = new byte[2];
                bytes[0] = 0;
                bytes[1] = 10;
                currentReq.setOpCode((short)10);
                return bytes;
            }
            else
            {
                currentReq.setOpCode((short)10);
                currentReq.setShouldTerminate(true);
                return null;
            }
        }
        else if(str[0].equals("DIRQ")){
            byte[] bytes = new byte[2];
            bytes[0] = 0;
            bytes[1] = 6;
            currentReq.setOpCode((short)6);
            return bytes;
        }
        else if(str[0].equals("RRQ")){
            File file = new File(pathToClient + "/" + str[1]);
            boolean created = false;
            try {
                created = file.createNewFile();
            } catch (IOException e) {}
            if (created)
            {
                byte[] bytes = new byte[2 + str[1].length() + 1];
                bytes[0] = 0;
                bytes[1] = 1;
                System.arraycopy(str[1].getBytes(), 0, bytes, 2, str[1].length());
                bytes[2 + str[1].length()] = 0;
                currentReq.setOpCode((short)1);
                currentReq.setFileName(str[1]);
                return bytes;
            }
            else
            {
                System.out.println("file already exists");
                return null;
            }
        }
        else if(str[0].equals("WRQ")){
            File file = new File(pathToClient + "/" + str[1]);
            if (!file.exists())
            {
                System.out.println("file does not exists");
                return null;
            }
            byte[] bytes = new byte[2 + str[1].length() + 1];
            bytes[0] = 0;
            bytes[1] = 2;
            System.arraycopy(str[1].getBytes(), 0, bytes, 2, str[1].length());
            currentReq.setOpCode((short)2);
            currentReq.setFileName(str[1]);
            return bytes;
        }
        return message;
    }
    
}

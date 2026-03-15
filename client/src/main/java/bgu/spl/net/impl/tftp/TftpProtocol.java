package bgu.spl.net.impl.tftp;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;

import bgu.spl.net.api.MessagingProtocol;

public class TftpProtocol implements MessagingProtocol<byte []>{
    private boolean shouldTerminate = false;
    private CurrentClientReq currentReq;

    private String pathToClient;
    
    // for data packets - RRQ
    private ByteArrayOutputStream tempDataToUpload;

    // for data packets - WRQ
    private byte[] data;

    public TftpProtocol(CurrentClientReq currentReq) {
        this.currentReq = currentReq;
        tempDataToUpload = new ByteArrayOutputStream();
        pathToClient = "./";//System.getProperty("user.dir") + "/client";
    }

    @Override
    public byte [] process(byte[] msg) {
        byte [] ans = null;
        short opCode = byteToShort(Arrays.copyOfRange(msg, 0, 2));
        // Data
        if (opCode == 3)
        {
            ans = datatPacket(msg);
        }
        // Acknowledge
        else if (opCode == 4)
        {
            short blockNum = byteToShort(Arrays.copyOfRange(msg, 2, 4));
            System.out.println("ACK " + blockNum);

            // Write Request - WRQ - I need to send data
            if (currentReq.getOpCode() == 2)
            {
                if (blockNum == 0)
                {
                    blockNum++;
                    if (writeRequest())
                        ans = sendDataPacket(blockNum);
                }
                else
                {
                    blockNum++;
                    ans = sendDataPacket(blockNum);
                }
            }
            else if (currentReq.getOpCode() == 10)
            {
                shouldTerminate = true;
            }
            else if (currentReq.getOpCode() == 7)
            {
                currentReq.setLoggedIn(true);
            }
        }
        // Erooor
        else if (opCode == 5)
        {
           short errorCode = byteToShort(Arrays.copyOfRange(msg, 2, 4));
           String errorMsg = "";
           if (msg.length > 4)
               errorMsg = new String(Arrays.copyOfRange(msg, 4, msg.length - 1));
           System.out.println("ERROR " + errorCode + " " + errorMsg);
           if(currentReq.getOpCode() == 1){
                deleteFile();
           }
        }
        // Broadcast
        else if (opCode == 9)
        {
            String delOrAdd;
            if (msg[2] == 0)
            {
                delOrAdd = " deleted";
            }
            else
            {
                delOrAdd = "added";
            }
            System.out.println("BCAST " + delOrAdd + " " + currentReq.getFileName());
        }
        return ans;
    }

    private void deleteFile() {
        File file = new File(currentReq.getFileName());
        file.delete();
        System.out.println("deleted created file");
    }

    private byte[] datatPacket(byte[] msg) 
    {
        short packetSize = byteToShort(Arrays.copyOfRange(msg, 2, 4));
        short blockNum = byteToShort(Arrays.copyOfRange(msg, 4, 6));
        try {
            tempDataToUpload.write(Arrays.copyOfRange(msg, 6, msg.length));
        } catch (IOException e) {}
        // Read Request - RRQ
        if (currentReq.getOpCode() == 1)
        {
            if (packetSize < 512)
            {
                try {
                    uploadFile(tempDataToUpload.toByteArray());
                } catch (IOException e) {}
                System.out.println("RRQ " + currentReq.getFileName() + " complete");
                tempDataToUpload.reset();
            }
        }
        // DIR Request - DIRQ
        else if (currentReq.getOpCode() == 6)
        {
            // If the packet size is less than 512, the LOGRQ is complete
            if (packetSize < 512)
            {
                printLog();
            }
        }
        return sendAck(blockNum);
    }

    // Print the log
    private void printLog() {
        String log = new String(tempDataToUpload.toByteArray());
        String [] logArr = log.split("\0");
        for (String s : logArr)
        {
            System.out.println(s);
        }
        tempDataToUpload.reset();
    }

    private byte[] sendAck(short ackNum) {
        byte[] ack = new byte[4];
        ack[0] = 0;
        ack[1] = 4;
        byte [] blockNum = shortToBytes(ackNum);
        ack[2] = blockNum[0];
        ack[3] = blockNum[1];
        return ack;
    }

    private void uploadFile(byte[] fileContent) throws IOException 
    {
        String filePath = pathToClient + "/" + currentReq.getFileName();
        try (FileOutputStream fos = new FileOutputStream(filePath)) {
            fos.write(fileContent);
        }
    }

    private boolean writeRequest() 
    {
        String fileName = currentReq.getFileName();
        File file = new File(pathToClient + "/" + fileName);
        if (file.exists())
        {
            try {
                // read the file and saves it in data
                data = fileToBytes(pathToClient + "/" + fileName);
            } catch (IOException e) {}
            return true;
        }
        else
        {
            // File not found – RRQ DELRQ of non-existing file.
            System.out.println("ERROR 1 File not found");
            return false;
        }
    }

    private short byteToShort(byte[] opBytes) {
        return (short) ((short)(opBytes[0] &0xFF) << 8 | (short) (opBytes[1] &0xFF));
    }

    private byte[] shortToBytes(short num) {
        byte[] opBytes = new byte[2];
        opBytes[0] = (byte)(num >> 8);
        opBytes[1] = (byte) (num & 0xff);
        return opBytes;
    }

    @Override
    public boolean shouldTerminate() {
        return shouldTerminate;
    }

    private byte[] fileToBytes(String filePath) throws IOException 
    {
            Path path = Paths.get(filePath);
            return Files.readAllBytes(path);
    }

    private byte [] sendDataPacket(short dataBlockNum) 
    {
        int start = (dataBlockNum - 1) * 512;
        
        // if it is the last ack
        if (start < data.length)
        {
            int end = (dataBlockNum) * 512;

            // if this is the last packet to send
            if (end >= data.length)
                end = data.length;

            // copy the data from the file to the packet
            byte [] onlyDataPacket = Arrays.copyOfRange(data, (dataBlockNum - 1) * 512, end);

            byte[] packet = new byte[6 + onlyDataPacket.length];
            byte [] blockNum = shortToBytes(dataBlockNum);
            packet[0] = 0;
            packet[1] = 3;
            byte [] packetSize = shortToBytes((short)onlyDataPacket.length);
            packet[2] = packetSize[0];
            packet[3] = packetSize[1];
            packet[4] = blockNum[0];
            packet[5] = blockNum[1];
            System.arraycopy(onlyDataPacket, 0, packet, 6, onlyDataPacket.length);
            return packet;
        }
        else
        {
            System.out.println("WRQ " + currentReq.getFileName() + " complete");
        }
        return null;
    }
}
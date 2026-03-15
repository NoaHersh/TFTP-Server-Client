package bgu.spl.net.impl.tftp;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import bgu.spl.net.api.BidiMessagingProtocol;
import bgu.spl.net.srv.Connections;
import bgu.spl.net.srv.ConnectionsImpl;

public class TftpProtocol implements BidiMessagingProtocol<byte[]> {
    private boolean shouldTerminate = false;
    private int connectionId;
    private ConnectionsImpl<byte[]> connections;
    private byte[] data;
    private String pathToFiles;
    private ByteArrayOutputStream tempDataToUpload;
    private String fileNameToUpload;

    @Override
    public void start(int connectionId, Connections<byte[]> connections) {
        this.shouldTerminate = false;
        this.connectionId = connectionId;
        this.connections = (ConnectionsImpl<byte[]>) connections;
        pathToFiles = "./Files";// System.getProperty("user.dir") + "/server/Files";
    }

    @Override
    public void process(byte[] message) {
        short opCode = byteToShort(Arrays.copyOfRange(message, 0, 2));
        // login request
        if (opCode == 7) {
            loginRequest(message);
        } else if (connections.isLoggedIn(connectionId)) {
            // Read request
            if (opCode == 1) {
                readRequest(message);
            }
            // Write request
            else if (opCode == 2) {
                writeRequest(message);
            }
            // Data packet
            else if (opCode == 3) {
                dataRequest(message);
            }
            // Acknowledgment
            else if (opCode == 4) {
                short blockNum = byteToShort(Arrays.copyOfRange(message, 2, 4));
                sendDataPacket((short) (blockNum + 1));
            }
            // Directory listining request
            else if (opCode == 6) {
                dirRequest(message);
            }
            // delete file request
            else if (opCode == 8) {
                deleteRequest(message);
            }
            // Disconnect
            else if (opCode == 10) {
                shouldTerminate = true;
                sendAck(shortToBytes((short) 0));
                connections.disconnect(connectionId);
            }
        } else {
            // User not logged in – Any opcode received before Login completes
            sendError(shortToBytes((short) 6));
        }
    }

    private void deleteRequest(byte[] message) {
        String fileName = new String(message, 2, message.length - 3, StandardCharsets.UTF_8);
        String path = pathToFiles + "/" + fileName;
        File fileToDelete = new File(path);
        if (fileToDelete.exists()) {
            // Attempt to delete the file
            boolean deletionSuccessful = fileToDelete.delete();

            // Check if deletion was successful
            if (deletionSuccessful)
                // Broadcast the deletion
                broadcastFile((byte) 0, fileName);
        } else {
            // File not found – RRQ DELRQ of non-existing file.
            sendError(shortToBytes((short) 1));
        }
    }

    private void dirRequest(byte[] message) {
        File folder = new File(pathToFiles);
        // Check if the specified path is a directory
        if (folder.exists()) {
            // Get a list of all files in the folder
            String[] fileList = folder.list();
            StringBuilder builder = new StringBuilder();

            // Concatenate file names with delimiter '\0'
            for (String fileName : fileList) {
                builder.append(fileName).append('\0');
            }
            builder = builder.deleteCharAt(builder.length() - 1);

            // Convert the concatenated string to a byte array
            try {
                data = builder.toString().getBytes("UTF-8");
            } catch (UnsupportedEncodingException e) {
            }

            sendDataPacket((short) 1);
        }
    }

    private void writeRequest(byte[] message) {
        String fileName = new String(message, 2, message.length - 3, StandardCharsets.UTF_8);
        File file = new File(pathToFiles + "/" + fileName);
        if (!file.exists()) {
            tempDataToUpload = new ByteArrayOutputStream();
            fileNameToUpload = fileName;
            sendAck(shortToBytes((short) 0));
        } else {
            // File not found – RRQ DELRQ of non-existing file.
            sendError(shortToBytes((short) 1));
        }
    }

    private void dataRequest(byte[] message) {
        byte[] blockNum = Arrays.copyOfRange(message, 4, 6);
        short packetSize = byteToShort(Arrays.copyOfRange(message, 2, 4));
        byte[] data = Arrays.copyOfRange(message, 6, message.length);
        tempDataToUpload.write(data, 0, data.length);
        if (packetSize < 512) {
            // Save the file into memory
            byte[] fileContent = tempDataToUpload.toByteArray();

            // Upload the file to the folder
            try {
                uploadFile(fileContent);
            } catch (IOException e) {
            }
        } else {
            sendAck(blockNum);
        }
    }

    private void uploadFile(byte[] fileContent) throws IOException {
        File folder = new File(pathToFiles);
        File file = new File(folder, fileNameToUpload);
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(fileContent);
        }
        broadcastFile((byte) 1, fileNameToUpload);
    }

    private void broadcastFile(byte delOrAdd, String fileNameStr) {
        byte[] fileName = fileNameStr.getBytes();
        byte[] message = new byte[fileName.length + 4];
        message[0] = 0;
        message[1] = (byte) 9;
        message[2] = delOrAdd;
        System.arraycopy(fileName, 0, message, 3, fileName.length);
        message[message.length - 1] = 0;
        connections.broadcast(message);
    }

    private void readRequest(byte[] message) {
        String fileName = new String(message, 2, message.length - 3, StandardCharsets.UTF_8);
        String path = pathToFiles + "/" + fileName;
        File file = new File(path);
        boolean fileExists = file.exists();

        if (fileExists) {
            try {
                // read the file and saves it in data
                data = fileToBytes(pathToFiles + "/" + fileName);
            } catch (IOException e) {
            }
            sendDataPacket((short) 1);
        } else {
            // File not found – RRQ DELRQ of non-existing file.
            sendError(shortToBytes((short) 1));
        }
    }

    private void loginRequest(byte[] message) {
        if (connections.isLoggedIn(connectionId)) {
            // User already logged in – Login username already connected.
            sendError(shortToBytes((short) 7));
        } else {
            // take the name from the message
            String name = new String(message, 2, message.length - 2, StandardCharsets.UTF_8);
            if (connections.isNameExists(name)) {
                // User already logged in – Login username already connected.
                sendError(shortToBytes((short) 7));
            } else {
                connections.userLoggedIn(connectionId, name);
                sendAck(shortToBytes((short) 0));
            }
        }
    }

    @Override
    public boolean shouldTerminate() {
        return shouldTerminate;
    }

    private short byteToShort(byte[] opBytes) {
        return (short) ((short) (opBytes[0] & 0xFF) << 8 | (short) (opBytes[1] & 0xFF));
    }

    private byte[] shortToBytes(short num) {
        byte[] opBytes = new byte[2];
        opBytes[0] = (byte) (num >> 8);
        opBytes[1] = (byte) (num & 0xff);
        return opBytes;
    }

    private void sendAck(byte[] ackNum) {
        byte[] ack = new byte[4];
        ack[0] = 0;
        ack[1] = 4;
        ack[2] = ackNum[0];
        ack[3] = ackNum[1];
        connections.send(connectionId, ack);
    }

    private void sendError(byte[] errorNum) {
        byte[] error = new byte[5];
        error[0] = 0;
        error[1] = 5;
        error[2] = errorNum[0];
        error[3] = errorNum[1];
        error[4] = 0;
        connections.send(connectionId, error);
    }

    private void sendDataPacket(short dataBlockNum) {
        int start = (dataBlockNum - 1) * 512;
        // if it is the last ack
        if (start < data.length) {
            System.out.println("Sending data packet " + dataBlockNum);
            int end = (dataBlockNum) * 512;

            // if this is the last packet to send
            if (end >= data.length) {
                end = data.length;
            }

            // copy the data from the file to the packet
            byte[] onlyDataPacket = Arrays.copyOfRange(data, (dataBlockNum - 1) * 512, end);

            byte[] packet = new byte[6 + onlyDataPacket.length];
            byte[] blockNum = shortToBytes(dataBlockNum);
            packet[0] = 0;
            packet[1] = 3;
            byte[] packetSize = shortToBytes((short) onlyDataPacket.length);
            packet[2] = packetSize[0];
            packet[3] = packetSize[1];
            packet[4] = blockNum[0];
            packet[5] = blockNum[1];
            System.arraycopy(onlyDataPacket, 0, packet, 6, onlyDataPacket.length);
            connections.send(connectionId, packet);
        }
    }

    private byte[] fileToBytes(String filePath) throws IOException {
        Path path = Paths.get(filePath);
        return Files.readAllBytes(path);
    }
}
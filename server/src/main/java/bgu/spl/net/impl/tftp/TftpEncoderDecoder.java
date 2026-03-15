package bgu.spl.net.impl.tftp;

import java.util.Arrays;
import bgu.spl.net.api.MessageEncoderDecoder;

public class TftpEncoderDecoder implements MessageEncoderDecoder<byte[]> {
    private byte[] bytes = new byte[1 << 10];
    private int len = 0;
    private short opCode = 0;
    short packetSize;

    @Override
    public byte[] decodeNextByte(byte nextByte) {
        pushByte(nextByte);
        if(len==2) {   
            opCode = getShort(Arrays.copyOfRange(bytes, 0, 2));
            if (opCode == 6 || opCode == 10) //dir or disc
            {
                return popBytes();
            }
        }
        else if(len >= 2 && opCode != 3 && opCode != 4) //if opCode is 1\2\7\8
        {     
            if(nextByte == '\0') //end mark
            {
                return popBytes();
            }
        }   
        else if(opCode == 3) //data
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
        return message;
    }
}
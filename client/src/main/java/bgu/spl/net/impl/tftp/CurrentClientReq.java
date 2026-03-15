package bgu.spl.net.impl.tftp;

public class CurrentClientReq {
    private short opCode = 0;
    private String fileName ="";
    private boolean isLoggedIn = false;
    private boolean shouldTerminate = false;

    public void setOpCode(short opCode) {
        this.opCode = opCode;
    }

    public short getOpCode() {
        return opCode;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getFileName() {
        return fileName;
    }

    public void setLoggedIn(boolean isLoggedIn) {
        this.isLoggedIn = isLoggedIn;
    }

    public boolean isLoggedIn() {
        return isLoggedIn;
    }

    public void setShouldTerminate(boolean shouldTerminate) {
        this.shouldTerminate = shouldTerminate;
    }

    public boolean shouldTerminate() {
        return shouldTerminate;
    }
}

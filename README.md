# Extended TFTP Server & Client

## Overview
This project implements an extended Trivial File Transfer Protocol (TFTP) server and client in Java. It supports multiple concurrent users performing file operations such as uploading, downloading, deleting, and listing files. The server also broadcasts real-time announcements to all logged-in clients whenever a file is added or removed from the system.

## Technical Highlights
* **Client-Server Architecture:** Implemented a robust Thread-Per-Client (TPC) server capable of handling multiple concurrent connections using thread-safe data structures (`ConcurrentHashMap`).
* **Custom Binary Protocol:** Engineered bi-directional message passing with strict byte-level encoding/decoding, utilizing Big-Endian formatting for accurate network data transmission.
* **Multithreaded Client:** The client operates using two parallel threads—one for handling keyboard input commands and another for continuously listening to socket responses.
* **Design Patterns:** Built with a decoupled architecture using generic interfaces (`Connections<T>`, `BidiMessagingProtocol<T>`), allowing the server engine to remain completely agnostic to the specific protocol implementation.

## Getting Started

### Prerequisites
* Java Development Kit (JDK)
* Apache Maven

### Compilation
Navigate to both the `server` and `client` directories and compile them using Maven:

    mvn compile

### Execution

**To run the Server:**
From the `server` folder, execute:

    mvn exec:java -Dexec.mainClass="bgu.spl.net.impl.tftp.TftpServer" -Dexec.args="<port>"

**To run the Client:**
From the `client` folder, execute:

    mvn exec:java -Dexec.mainClass="bgu.spl.net.impl.tftp.TftpClient" -Dexec.args="<server_ip> <port>"
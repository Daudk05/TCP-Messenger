import java.io.*;
import java.net.*;
import java.util.Scanner;
import java.nio.file.*;

public class TCPClient {

    public static void main(String[] args) throws Exception {

        Scanner input = new Scanner(System.in);

        Socket clientSocket = new Socket("64.187.251.105", 6789);

        DataOutputStream outToServer =
                new DataOutputStream(
                        clientSocket.getOutputStream());

        DataInputStream inFromServer =
                new DataInputStream(
                        clientSocket.getInputStream());

        // Login
        System.out.println("--- Instant Messenger ---");

        System.out.print("Enter username: ");
        String username = input.nextLine();

        System.out.print("Enter password: ");
        String password = input.nextLine();

        outToServer.writeUTF(username);
        outToServer.writeUTF(password);
        outToServer.flush();

        String response = inFromServer.readUTF();

        System.out.println(response);

        if (!response.equals("Login successful!")) {

            clientSocket.close();
            return;
        }

        // Thread for receiving messages and files
        Thread receiverThread = new Thread(() -> {

            try {

                while (true) {

                    String type = inFromServer.readUTF();

                    if (type.equals("MESSAGE")) {

                        String message = inFromServer.readUTF();

                        System.out.println("\n" + message);
                    }

                    else if (type.equals("FILE")) {

                        String sender = inFromServer.readUTF();
                        String fileName = inFromServer.readUTF();

                        int fileSize = inFromServer.readInt();

                        if (fileSize < 0 || fileSize > 10485760) {
                            throw new IOException("Invalid file size.");
                        }

                        byte[] fileData = new byte[fileSize];

                        inFromServer.readFully(fileData);

                        // Create a folder for received files
                        Path folder = Paths.get(
                                "received_" + username);

                        Files.createDirectories(folder);

                        // Save the received file
                        String safeName =
                                Paths.get(fileName)
                                        .getFileName().toString();

                        Path filePath = folder.resolve(safeName);

                        // Avoid overwriting existing files
                        int number = 1;

                        while (Files.exists(filePath)) {

                            filePath = folder.resolve(
                                    number + "_" + safeName);

                            number++;
                        }

                        Files.write(filePath, fileData,
                                StandardOpenOption.CREATE_NEW);

                        System.out.println(
                                "\nFile received from " + sender);

                        System.out.println(
                                "Saved to: " + filePath);
                    }
                }

            } catch (IOException e) {

                if (!clientSocket.isClosed()) {
                    System.out.println(
                            "\nConnection to server ended.");
                }
            }
        });

        receiverThread.setDaemon(true);
        receiverThread.start();

        // Main menu
        while (true) {

            System.out.println("\n--- Main Menu ---");
            System.out.println("1. Send message");
            System.out.println("2. Send file");
            System.out.println("3. View client status");
            System.out.println("4. Logout");

            System.out.print("Enter choice: ");
            String choice = input.nextLine();

            if (choice.equals("1")) {

                System.out.print("Send to: ");
                String receiver = input.nextLine();

                System.out.print("Enter message: ");
                String message = input.nextLine();

                if (message.length() > 10000) {
                    System.out.println("Message is too long.");
                    continue;
                }

                outToServer.writeUTF("MESSAGE");
                outToServer.writeUTF(receiver);
                outToServer.writeUTF(message);
                outToServer.flush();
            }

            else if (choice.equals("2")) {

                System.out.print("Send file to: ");
                String receiver = input.nextLine();

                System.out.print("Enter file path: ");
                String filePath = input.nextLine();

                File file = new File(filePath);

                if (!file.isFile()) {

                    System.out.println("File not found.");
                    continue;
                }

                if (file.length() > 10485760) {

                    System.out.println("File exceeds 10 MB.");
                    continue;
                }

                byte[] fileData;

                try {
                    fileData = Files.readAllBytes(file.toPath());
                } catch (IOException e) {
                    System.out.println("Cannot read file.");
                    continue;
                }

                if (fileData.length > 10485760) {
                    System.out.println("File exceeds 10 MB.");
                    continue;
                }

                outToServer.writeUTF("FILE");
                outToServer.writeUTF(receiver);
                outToServer.writeUTF(file.getName());
                outToServer.writeInt(fileData.length);
                outToServer.write(fileData);
                outToServer.flush();
            }

            else if (choice.equals("3")) {

                outToServer.writeUTF("STATUS");
                outToServer.flush();
            }

            else if (choice.equals("4")) {

                outToServer.writeUTF("LOGOUT");
                outToServer.flush();

                System.out.println("Logged out.");

                clientSocket.close();
                break;
            }

            else {

                System.out.println("Invalid choice.");
            }
        }

        input.close();
    }
}

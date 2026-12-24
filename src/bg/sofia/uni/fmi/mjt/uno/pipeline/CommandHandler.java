package bg.sofia.uni.fmi.mjt.uno.pipeline;

import bg.sofia.uni.fmi.mjt.uno.command.Command;
import bg.sofia.uni.fmi.mjt.uno.command.CommandFactory;
import bg.sofia.uni.fmi.mjt.uno.command.CommandType;
import bg.sofia.uni.fmi.mjt.uno.command.commands.AcceptEffectCommand;
import bg.sofia.uni.fmi.mjt.uno.command.commands.DrawCommand;
import bg.sofia.uni.fmi.mjt.uno.command.commands.LoginCommand;
import bg.sofia.uni.fmi.mjt.uno.command.commands.PlayCommand;
import bg.sofia.uni.fmi.mjt.uno.command.commands.PlayJokerCommand;
import bg.sofia.uni.fmi.mjt.uno.command.commands.StartCommand;
import bg.sofia.uni.fmi.mjt.uno.command.commands.StopUnoCommand;
import bg.sofia.uni.fmi.mjt.uno.command.commands.UnoCommand;
import bg.sofia.uni.fmi.mjt.uno.repositories.SessionRepository;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.nio.file.Paths;

public final class CommandHandler {

    private static final Path ERROR_FILE_PATH = Paths.get("logs", "errors.txt");


    public static void handleCommand(Session session, String line, SessionRepository sessionRepository) {

        session.beginResponse();

        try {
            Command command = null;

            try {
                command = CommandFactory.create(line, session);

                if (command.commandType() == CommandType.LOGIN) {
                    LoginCommand loginCommand = (LoginCommand) command;
                    String username = loginCommand.getUsername();

                    Session old = sessionRepository.getByUsername(username);
                    if (old != null && old != session) {

                        sessionRepository.removeSession(old);
                        try {
                            var selectionKey = old.getSelectionKey();
                            if (selectionKey != null) {
                                selectionKey.cancel();
                                if (selectionKey.channel() != null) {
                                    selectionKey.channel().close();
                                }
                            }
                        } catch (IOException e) {
                            // To be ignored
                        }
                    }
                }

                command.execute();

                if (command.commandType() == CommandType.LOGIN) {
                    sessionRepository.registerUsername(session, session.getUsername());
                } else if (command.commandType() == CommandType.LOGOUT) {
                    sessionRepository.unregisterUsername(session);
                }

                switch (command.commandType()) {
                    case START -> {
                        StartCommand startCommand = (StartCommand) command;
                        sessionRepository.broadcastToGame(startCommand.getGameId(), StartCommand.getStartMessage());
                    }
                    case PLAY -> {
                        PlayCommand playCommand = (PlayCommand) command;
                        sessionRepository.broadcastToGame(playCommand.getGameId(), playCommand.getBroadcastMessage());
                    }
                    case PLAY_JOKER -> {
                        PlayJokerCommand playJokerCommand = (PlayJokerCommand) command;
                        sessionRepository.broadcastToGame(playJokerCommand.getGameId(),
                            playJokerCommand.getBroadcastMessage());
                    }
                    case DRAW -> {
                        DrawCommand drawCommand = (DrawCommand) command;
                        sessionRepository.broadcastToGame(drawCommand.getGameId(), drawCommand.getBroadcastMessage());
                    }
                    case ACCEPT_EFFECT -> {
                        AcceptEffectCommand acceptCommand = (AcceptEffectCommand) command;
                        sessionRepository.broadcastToGame(acceptCommand.getGameId(),
                            acceptCommand.getBroadcastMessage());
                    }
                    case UNO -> {
                        UnoCommand unoCommand = (UnoCommand) command;
                        sessionRepository.broadcastToGame(unoCommand.getGameId(), unoCommand.getBroadcastMessage());
                    }
                    case STOP_UNO -> {
                        StopUnoCommand stopUnoCommand = (StopUnoCommand) command;
                        sessionRepository.broadcastToGame(stopUnoCommand.getGameId(),
                            stopUnoCommand.getBroadcastMessage());
                    }
                    default -> {
                    }
                }

            } catch (IOException e) {

                writeExceptionToFile(ERROR_FILE_PATH, e);

            } catch (Exception e) {

                writeExceptionToFile(ERROR_FILE_PATH, e);

                try {
                    String userMessage = e.getMessage() == null
                        ? "Error occurred"
                        : e.getMessage();

                    session.write(userMessage + System.lineSeparator());

                } catch (IOException io) {
                    throw new UncheckedIOException(
                        "Failed to reply to client after error: " + io.getMessage(),
                        io
                    );
                }
            }

        } finally {
            session.finishResponse();
        }
    }

    private static void writeExceptionToFile(Path filePath, Exception e) {
        try {
            File file = filePath.toFile();

            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }

            try (FileWriter fileWriter = new FileWriter(file, true);
                 BufferedWriter bufferedWriter = new BufferedWriter(fileWriter);
                 PrintWriter printWriter = new PrintWriter(bufferedWriter)) {

                printWriter.println("MESSAGE: " + e.getMessage());
                printWriter.println("STACKTRACE:");
                e.printStackTrace(printWriter);
                printWriter.println("----------------------------------------");
                printWriter.flush();
            }

        } catch (IOException io) {
            throw new UncheckedIOException("A problem occurred while writing to a file", io);
        }
    }
}

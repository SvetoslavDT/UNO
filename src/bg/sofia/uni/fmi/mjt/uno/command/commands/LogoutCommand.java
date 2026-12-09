package bg.sofia.uni.fmi.mjt.uno.command.commands;

import bg.sofia.uni.fmi.mjt.uno.command.Command;
import bg.sofia.uni.fmi.mjt.uno.command.CommandType;
import bg.sofia.uni.fmi.mjt.uno.exception.PlayerNotInGame;
import bg.sofia.uni.fmi.mjt.uno.game.Game;
import bg.sofia.uni.fmi.mjt.uno.nio.exceptions.ClientNotLogged;
import bg.sofia.uni.fmi.mjt.uno.pipeline.Session;
import bg.sofia.uni.fmi.mjt.uno.players.Player;
import bg.sofia.uni.fmi.mjt.uno.repositories.GameRepository;
import bg.sofia.uni.fmi.mjt.uno.repositories.PlayerRepository;
import bg.sofia.uni.fmi.mjt.uno.repositories.SessionRepository;

import java.io.IOException;

public final class LogoutCommand implements Command {

    private final Session session;

    public LogoutCommand(Session session) {
        this.session = session;
    }

    @Override
    public void execute() throws ClientNotLogged, IOException {
        if (session.getPlayer() == null) {
            throw new ClientNotLogged("Client needs to be logged to log out");
        }

        Player player = session.getPlayer();
        String username = player.getUsername();

        if ( player.inGame() && player.getInGame().isPresent()) {
            long gameId = player.getInGame().get();
            Game game = GameRepository.getGame(gameId);
            if (game != null && game.hasPlayer(username)) {
                try {
                    game.removePlayer(username);
                } catch (PlayerNotInGame ignored) {
                    // Alredy removed
                }
            }
        }

        SessionRepository.getInstance().unregisterUsername(session);

        session.write("Successfully logged out" + System.lineSeparator());
    }

    @Override
    public CommandType commandType() {
        return CommandType.LOGOUT;
    }
}

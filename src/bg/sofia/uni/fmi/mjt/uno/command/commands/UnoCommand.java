package bg.sofia.uni.fmi.mjt.uno.command.commands;

import bg.sofia.uni.fmi.mjt.uno.command.Command;
import bg.sofia.uni.fmi.mjt.uno.command.CommandType;
import bg.sofia.uni.fmi.mjt.uno.exception.WrongInGameAction;
import bg.sofia.uni.fmi.mjt.uno.game.Game;
import bg.sofia.uni.fmi.mjt.uno.nio.exceptions.ClientAlreadyLogged;
import bg.sofia.uni.fmi.mjt.uno.nio.exceptions.ClientNotLogged;
import bg.sofia.uni.fmi.mjt.uno.pipeline.Session;
import bg.sofia.uni.fmi.mjt.uno.repositories.GameRepository;

public final class UnoCommand implements Command {

    private final Session session;
    private long gameId;
    private String broadcastMessage;

    public UnoCommand(Session session) {
        this.session = session;
    }

    @Override
    public void execute() throws ClientNotLogged, ClientAlreadyLogged, WrongInGameAction {
        if (session.getPlayer() == null) {
            throw new ClientNotLogged("Client needs to be logged to use this command");
        } else if (!session.getPlayer().inGame()) {
            throw new ClientAlreadyLogged("Player is not in game");
        }

        gameId = session.getPlayer().getInGame().get();
        Game game = GameRepository.getGame(gameId);

        game.declareUno(session.getUsername());
        broadcastMessage = session.getPlayer().getGameName() + " called UNO!";
    }

    public long getGameId() {
        return gameId;
    }

    public String getBroadcastMessage() {
        return broadcastMessage;
    }

    @Override
    public CommandType commandType() {
        return CommandType.UNO;
    }
}

package bg.sofia.uni.fmi.mjt.uno.command.commands;

import bg.sofia.uni.fmi.mjt.uno.command.Command;
import bg.sofia.uni.fmi.mjt.uno.command.CommandType;
import bg.sofia.uni.fmi.mjt.uno.exception.InvalidGameStatusForAction;
import bg.sofia.uni.fmi.mjt.uno.exception.PlayerNotInGame;
import bg.sofia.uni.fmi.mjt.uno.exception.WrongInGameAction;
import bg.sofia.uni.fmi.mjt.uno.game.Game;
import bg.sofia.uni.fmi.mjt.uno.nio.exceptions.ClientAlreadyLogged;
import bg.sofia.uni.fmi.mjt.uno.nio.exceptions.ClientNotLogged;
import bg.sofia.uni.fmi.mjt.uno.pipeline.Session;
import bg.sofia.uni.fmi.mjt.uno.players.Player;
import bg.sofia.uni.fmi.mjt.uno.repositories.GameRepository;

public final class StopUnoCommand implements Command {

    private final Session session;
    private final String targetDisplayName;
    private long gameId;
    private String broadcastMessage;

    public StopUnoCommand(Session session, String targetDisplayName) {
        this.session = session;
        this.targetDisplayName = targetDisplayName;
    }

    @Override
    public void execute()
        throws ClientNotLogged, ClientAlreadyLogged, WrongInGameAction, InvalidGameStatusForAction, PlayerNotInGame {
        if (session.getPlayer() == null) {
            throw new ClientNotLogged("Client needs to be logged to use this command");
        } else if (!session.getPlayer().inGame()) {
            throw new ClientAlreadyLogged("Player is not in game");
        }

        gameId = session.getPlayer().getInGame().get();
        Game game = GameRepository.getGame(gameId);
        String callerDisplayName = session.getPlayer().getGameName();

        Player target = game.stopUno(session.getUsername(), callerDisplayName);
        int cardsLeft = target.getDeck().getSize();
        int drawn = cardsLeft - 1;
        broadcastMessage = callerDisplayName + " caught " + target.getGameName()
            + " with STOP UNO! " + target.getGameName() + " drew "
            + drawn + (drawn == 1 ? " card" : " cards")
            + " (" + cardsLeft + (cardsLeft == 1 ? " card left)" : " cards left)");
    }

    public long getGameId() {
        return gameId;
    }

    public String getBroadcastMessage() {
        return broadcastMessage;
    }

    @Override
    public CommandType commandType() {
        return CommandType.STOP_UNO;
    }
}

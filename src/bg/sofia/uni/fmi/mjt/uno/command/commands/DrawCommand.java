package bg.sofia.uni.fmi.mjt.uno.command.commands;

import bg.sofia.uni.fmi.mjt.uno.command.Command;
import bg.sofia.uni.fmi.mjt.uno.command.CommandType;
import bg.sofia.uni.fmi.mjt.uno.exception.InvalidGameStatusForAction;
import bg.sofia.uni.fmi.mjt.uno.exception.PendingEffectNotAccepted;
import bg.sofia.uni.fmi.mjt.uno.exception.PlayerNotInGame;
import bg.sofia.uni.fmi.mjt.uno.exception.PlayerNotInTurn;
import bg.sofia.uni.fmi.mjt.uno.exception.WrongInGameAction;
import bg.sofia.uni.fmi.mjt.uno.nio.exceptions.ClientAlreadyLogged;
import bg.sofia.uni.fmi.mjt.uno.nio.exceptions.ClientNotLogged;
import bg.sofia.uni.fmi.mjt.uno.pipeline.Session;
import bg.sofia.uni.fmi.mjt.uno.repositories.GameRepository;

import java.io.IOException;

public final class DrawCommand implements Command {

    private final Session session;
    private long gameId;
    private String broadcastMessage;

    public DrawCommand(Session session) {
        this.session = session;
    }

    @Override
    public void execute()
        throws ClientNotLogged, ClientAlreadyLogged, WrongInGameAction, PlayerNotInTurn, InvalidGameStatusForAction,
        PlayerNotInGame, PendingEffectNotAccepted, IOException {
        if (session.getPlayer() == null) {
            throw new ClientNotLogged("Client needs to be logged to use this command");
        } else if (!session.getPlayer().inGame()) {
            throw new ClientAlreadyLogged("Player is not in game");
        }

        gameId = session.getPlayer().getInGame().get();
        int before = session.getPlayer().getDeck().getSize();
        GameRepository.getGame(gameId).playerDrawCard(session.getUsername());
        int after = session.getPlayer().getDeck().getSize();

        if (after > before) {
            var drawnCard = session.getPlayer().getDeck().peekTopCard();
            session.write("You drew: " + drawnCard + System.lineSeparator());
        }

        broadcastMessage = session.getPlayer().getGameName() + " drew a card (" + after +
            (after == 1 ? " card left)" : " cards left)");
    }

    public long getGameId() {
        return gameId;
    }

    public String getBroadcastMessage() {
        return broadcastMessage;
    }

    @Override
    public CommandType commandType() {
        return CommandType.DRAW;
    }
}

package bg.sofia.uni.fmi.mjt.uno.game;

import bg.sofia.uni.fmi.mjt.uno.cards.Deck;
import bg.sofia.uni.fmi.mjt.uno.cards.enums.ActionType;
import bg.sofia.uni.fmi.mjt.uno.cards.enums.CardType;
import bg.sofia.uni.fmi.mjt.uno.cards.enums.ColorType;
import bg.sofia.uni.fmi.mjt.uno.cards.enums.JokerType;
import bg.sofia.uni.fmi.mjt.uno.cards.types.ActionCard;
import bg.sofia.uni.fmi.mjt.uno.cards.types.Card;
import bg.sofia.uni.fmi.mjt.uno.cards.types.JokerCard;
import bg.sofia.uni.fmi.mjt.uno.exception.InvalidGameStatusForAction;
import bg.sofia.uni.fmi.mjt.uno.exception.MaximumNumberOfPlayersReached;
import bg.sofia.uni.fmi.mjt.uno.exception.CardIdException;
import bg.sofia.uni.fmi.mjt.uno.exception.NotEnoughPlayersInGame;
import bg.sofia.uni.fmi.mjt.uno.exception.NumberOfPlayersError;
import bg.sofia.uni.fmi.mjt.uno.exception.PendingEffectNotAccepted;
import bg.sofia.uni.fmi.mjt.uno.exception.PlayerNotInGame;
import bg.sofia.uni.fmi.mjt.uno.exception.PlayerNotInTurn;
import bg.sofia.uni.fmi.mjt.uno.exception.PlayerWithThatUsernameAlreadyLogged;
import bg.sofia.uni.fmi.mjt.uno.exception.WrongInGameAction;
import bg.sofia.uni.fmi.mjt.uno.players.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

public class Game {

    private static final Random RANDOM = new Random();
    private static final int MINIMUM_PLAYERS = 2;
    private static final int TWO_CARDS_COUNT = 2;
    private static final int FOUR_CARDS_COUNT = 4;
    private static final short STARTING_CARD_COUNT = 7;
    private static final int MAXIMUM_PLAYERS = 10;

    private final Map<String, Player> players;
    private final List<String> playerTurns;
    private final Set<String> spectatingPlayers;
    private final List<Card> cardHistory;

    private final Deck drawDeck;
    private final Deck putDeck;

    private final String gameMaker;
    private final long gameID;
    private final int maxNumberOfPlayers;
    private GameStatus status;
    private final GameSummary gameSummary;

    private PendingEffect pendingEffect;
    private boolean clockWiseRotation;
    private int currentPlayerIndex;
    private ColorType currentColorType;
    private String lastLoser;

    private boolean awaitingInitialColor;

    private final Set<String> unoDeclared;

    public Game(String gameMaker, int maxNumberOfPlayers, long gameID) throws NumberOfPlayersError {
        if (maxNumberOfPlayers > MAXIMUM_PLAYERS || maxNumberOfPlayers < MINIMUM_PLAYERS) {
            throw new NumberOfPlayersError("Max number of players is" + MAXIMUM_PLAYERS
                + "and minimum is " + MINIMUM_PLAYERS + ". Prohibited making a game of " + maxNumberOfPlayers);
        }

        this.players = new HashMap<>();
        this.playerTurns = new ArrayList<>();
        this.spectatingPlayers = new HashSet<>();
        this.cardHistory = new ArrayList<>();

        this.gameMaker = gameMaker;
        this.maxNumberOfPlayers = maxNumberOfPlayers;
        this.status = GameStatus.AVAILABLE;
        this.gameSummary = new GameSummary();

        this.drawDeck = new Deck(false);
        this.putDeck = new Deck(true);

        this.gameID = gameID;

        this.pendingEffect = null;
        this.clockWiseRotation = true;
        this.currentPlayerIndex = 0;
        this.currentColorType = null;

        this.awaitingInitialColor = false;

        this.unoDeclared = new HashSet<>();
    }

    public void startGame()
        throws NotEnoughPlayersInGame, InvalidGameStatusForAction {
        if (status != GameStatus.AVAILABLE) {
            throw new InvalidGameStatusForAction("Can't start the game because it has" + status.toString());
        } else if (players.size() < MINIMUM_PLAYERS) {
            throw new NotEnoughPlayersInGame("Needed at least " + MINIMUM_PLAYERS + " to start a game");
        }
        status = GameStatus.STARTED;
        for (Player player : players.values()) {
            player.drawCards(drawDeck.getNCards(STARTING_CARD_COUNT));
        }

        Card firstCard = drawDeck.getTopCard();
        while (firstCard.getCardType() == CardType.JOKER
            && ((JokerCard) firstCard).getJokerType() == JokerType.PLUS_FOUR) {
            drawDeck.shuffleCardIn(firstCard, RANDOM);
            firstCard = drawDeck.getTopCard();
        }

        if (firstCard.getCardType() == CardType.JOKER) {
            awaitingInitialColor = true;
            putDeck.fillDeck(firstCard);
        } else {
            playCard(firstCard, Optional.empty());
            putDeck.putCard(firstCard);
        }

        cardHistory.add(firstCard);
    }

    public Card playCardAction(String username, short cardId, Optional<ColorType> chosenColor)
        throws InvalidGameStatusForAction, PlayerNotInGame, PlayerNotInTurn, WrongInGameAction, CardIdException,
        PendingEffectNotAccepted {

        playCardActionChecks(username, cardId, chosenColor);

        throwExceptionIfCardShouldChangeColor(username, cardId, chosenColor);
        Card card = players.get(username).getDeck().drawSpesificCard(cardId);

        playCard(card, chosenColor);

        putDeck.putCard(card);
        cardHistory.add(card);

        boolean playerWon = checkIfPlayerWins(username);

        if (status == GameStatus.ENDED || playerTurns.isEmpty()) {
            return card;
        }

        if (!playerWon || !clockWiseRotation) {
            movePlayerIndex();
        }

        return card;
    }

    private void endGame() throws PlayerNotInGame {
        status = GameStatus.ENDED;

        if (!playerTurns.isEmpty()) {
            lastLoser = playerTurns.getFirst();
            gameSummary.addLoser(lastLoser);
            removePlayer(lastLoser);
        }
    }

    private void playCard(Card card, Optional<ColorType> chosenColor) {
        if (card.getCardType() == CardType.JOKER) {

            currentColorType = chosenColor.get();
            JokerCard jokerCard = (JokerCard) card;
            if (jokerCard.getJokerType() == JokerType.PLUS_FOUR) {
                pendingEffect = PendingEffect.DRAW_FOUR;
            }

        } else if (card.getCardType() == CardType.ACTION) {

            ActionCard actionCard = (ActionCard) card;
            if (actionCard.getActionType() == ActionType.PLUS_TWO) {
                pendingEffect = PendingEffect.DRAW_TWO;
            } else if (actionCard.getActionType() == ActionType.SKIP) {
                movePlayerIndex();
            } else if (actionCard.getActionType() == ActionType.REVERSE) {
                if (players.size() == MINIMUM_PLAYERS) {
                    movePlayerIndex();
                } else {
                    reverseRotation();
                }
            }
            currentColorType = card.getColor();

        } else if (card.getCardType() == CardType.NUMBER) {
            currentColorType = card.getColor();
        }
    }

    public void acceptEffect(String username)
        throws PlayerNotInTurn, InvalidGameStatusForAction, PlayerNotInGame, WrongInGameAction {
        throwExceptionIfGameHasNotStarted();
        throwExceptionIfPlayerIsSpectating(username);
        throwExceptionIfPlayerNotInGame(username);
        throwExceptionIfNotPlayersTurn(username);

        if (pendingEffect == null) {
            throw new WrongInGameAction("No pending effect to accept");
        } else if (pendingEffect == PendingEffect.DRAW_TWO) {
            drawCards(username, TWO_CARDS_COUNT);
        } else if (pendingEffect == PendingEffect.DRAW_FOUR) {
            drawCards(username, FOUR_CARDS_COUNT);
        }

        pendingEffect = null;
        movePlayerIndex();
    }

    public boolean canPlayerDraw(String username) {
        if (spectatingPlayers.contains(username) || awaitingInitialColor) {
            return false;
        }

        Card topCard = putDeck.peekTopCard();

        for (Card card : players.get(username).getDeck().getCards()) {
            if (card.canBePlayed(topCard, currentColorType)) {
                return false;
            }
        }

        return true;
    }

    private void drawCard(String username) {
        if (drawDeck.getSize() == 0 && putDeck.getSize() > 1) {
            Card topCard = putDeck.getTopCard();
            while (putDeck.getSize() > 0) {
                drawDeck.putCard(putDeck.getTopCard());
            }
            drawDeck.shuffleDeck();
            putDeck.putCard(topCard);
        }

        Card drawnCard = drawDeck.getTopCard();
        if (drawnCard != null) {
            players.get(username).drawCard(drawnCard);
            unoDeclared.remove(username);
        }
    }

    public void playerDrawCard(String username)
        throws WrongInGameAction, InvalidGameStatusForAction, PlayerNotInGame, PlayerNotInTurn,
        PendingEffectNotAccepted {
        throwExceptionIfGameHasNotStarted();
        throwExceptionIfPlayerIsSpectating(username);
        throwExceptionIfPlayerNotInGame(username);
        throwExceptionIfNotPlayersTurn(username);

        if (pendingEffect != null) {
            throw new PendingEffectNotAccepted("Pending effect must be accepted first");
        }
        if (!canPlayerDraw(username)) {
            throw new WrongInGameAction("Cannot draw");
        }

        drawCard(username);
        Card drawnCard = players.get(username).getDeck().peekTopCard();
        if (drawnCard != null && !drawnCard.canBePlayed(putDeck.peekTopCard(), currentColorType)) {
            movePlayerIndex();
        }
    }

    private void drawCards(String username, int count) {
        for (int i = 0; i < count; ++i) {
            drawCard(username);
        }
    }

    public void addPlayer(Player player, String username)
        throws PlayerWithThatUsernameAlreadyLogged, MaximumNumberOfPlayersReached, InvalidGameStatusForAction {
        if (status != GameStatus.AVAILABLE) {
            throw new InvalidGameStatusForAction("Can't join because the game status is " +
                status.toString().toLowerCase());
        } else if (players.size() >= maxNumberOfPlayers) {
            throw new MaximumNumberOfPlayersReached("Maximum number of " + maxNumberOfPlayers + " players reached");
        }

        String chosenName = (username != null) ? username : player.getUsername();
        if (isDisplayNameTaken(chosenName)) {
            throw new PlayerWithThatUsernameAlreadyLogged(
                "Display name \"" + chosenName + "\" is already taken in this game");
        }

        player.setGameName(chosenName);
        players.put(player.getUsername(), player);
        playerTurns.add(player.getUsername());

        player.setInGame(Optional.of(gameID));
    }

    public boolean hasPlayer(String username) {
        return players.containsKey(username);
    }

    private void shufflePlayerCardsInDrawDeck(Deck playerDeck) {
        for (Card card : playerDeck.getCards()) {
            drawDeck.shuffleCardIn(card, RANDOM);
        }
    }

    public void removePlayer(String username) throws PlayerNotInGame {
        if (username == null) {
            throw new IllegalArgumentException("Username cannot be null");
        }
        throwExceptionIfPlayerNotInGame(username);

        int toRemovePlayerIndex = playerTurns.indexOf(username);

        if (players.get(username).getDeck().getSize() != 0) {
            shufflePlayerCardsInDrawDeck(players.get(username).getDeck());
        } else {
            players.get(username).getDeck().clear();
        }

        players.get(username).setInGame(Optional.empty());
        players.get(username).setGameName(null);

        unoDeclared.remove(username);
        players.remove(username);
        playerTurns.remove(username);
        spectatingPlayers.remove(username);

        if (!playerTurns.isEmpty()) {
            if (toRemovePlayerIndex < currentPlayerIndex) {
                currentPlayerIndex--;
            } else if (toRemovePlayerIndex == currentPlayerIndex && !clockWiseRotation) {
                currentPlayerIndex = currentPlayerIndex == 0 ? playerTurns.size() - 1 : currentPlayerIndex - 1;
            }
            currentPlayerIndex %= playerTurns.size();
        } else {
            currentPlayerIndex = 0;
        }

        if (status == GameStatus.STARTED && players.size() < MINIMUM_PLAYERS) {
            endGame();
        }
    }

    private void movePlayerIndex() {
        if (clockWiseRotation) {
            currentPlayerIndex = (currentPlayerIndex + 1) % playerTurns.size();
        } else {
            currentPlayerIndex = currentPlayerIndex == 0 ? playerTurns.size() - 1 : currentPlayerIndex - 1;
        }
    }

    private void reverseRotation() {
        clockWiseRotation = !clockWiseRotation;
    }

    private void throwExceptionIfNotPlayersTurn(String username) throws PlayerNotInTurn {
        if (hasPlayer(username)) {
            if (playerTurns.indexOf(username) != currentPlayerIndex) {
                throw new PlayerNotInTurn("Player has to wait for his turn to play");
            }
        }
    }

    private void throwExceptionIfGameHasNotStarted() throws InvalidGameStatusForAction {
        if (status != GameStatus.STARTED) {
            throw new InvalidGameStatusForAction("Game hasn't started");
        }
    }

    private void throwExceptionIfPlayerNotInGame(String username) throws PlayerNotInGame {
        if (!hasPlayer(username)) {
            throw new PlayerNotInGame("Player \"" + username + "\" not present in the game");
        }
    }

    private void throwExceptionIfCardShouldChangeColor(String username, short cardId, Optional<ColorType> chosenColor)
        throws CardIdException {
        if (awaitingInitialColor) {
            awaitingInitialColor = false;
            return;
        }

        if (chosenColor.isPresent()) {
            Card card = players.get(username).getDeck().getSpecificCard(cardId);
            if (card.getCardType() != CardType.JOKER) {
                throw new CardIdException("Card was expected to be a joker to change color");
            }
        }
    }

    private void throwExceptionIfPlayerIsSpectating(String username) throws InvalidGameStatusForAction {
        if (spectatingPlayers.contains(username)) {
            throw new InvalidGameStatusForAction("Cannot do that while spectating");
        }
    }

    private void firstCardChangeColor(Optional<ColorType> chosenColor) {
        if (!awaitingInitialColor) {
            return;
        }

        if (chosenColor.isPresent()) {
            currentColorType = chosenColor.get();
        } else {
            ColorType[] colors = ColorType.values();
            currentColorType = colors[RANDOM.nextInt(colors.length)];
        }
    }

    private boolean checkIfPlayerWins(String username) throws PlayerNotInGame {
        Player winner = players.get(username);

        if (winner.getDeck().getSize() == 0) {
            gameSummary.addWinner(username);
            removePlayer(username);
            winner.setInGame(Optional.of(gameID));
            spectatingPlayers.add(username);
            return true;
        }
        return false;
    }

    public void removeSpectator(Player player) {
        spectatingPlayers.remove(player.getUsername());
        player.setInGame(Optional.empty());
        player.setGameName(null);
    }

    private void playCardActionChecks(String username, short cardId, Optional<ColorType> chosenColor)
        throws InvalidGameStatusForAction, PlayerNotInGame, PlayerNotInTurn, PendingEffectNotAccepted,
        WrongInGameAction, CardIdException {
        throwExceptionIfGameHasNotStarted();
        throwExceptionIfPlayerIsSpectating(username);
        throwExceptionIfPlayerNotInGame(username);
        throwExceptionIfNotPlayersTurn(username);

        if (pendingEffect != null) {
            throw new PendingEffectNotAccepted("Pending effect must be accepted first");
        } else if (canPlayerDraw(username)) {
            throw new WrongInGameAction("Player has to draw card");
        } else if (!players.get(username).getDeck().hasCard(cardId)) {
            throw new CardIdException("Card with id " + cardId + " does not exist");
        }

        Card handCard = players.get(username).getDeck().getSpecificCard(cardId);
        if (!awaitingInitialColor && !handCard.canBePlayed(putDeck.peekTopCard(), currentColorType)) {
            throw new WrongInGameAction("Can not play this specific card");
        }

        firstCardChangeColor(chosenColor);
    }

    public GameStatus getStatus() {
        return status;
    }

    public String getGameMaker() {
        return gameMaker;
    }

    public List<String> getPlayersNames() {
        return playerTurns;
    }

    public String peekTopCardOfPutDeck() throws InvalidGameStatusForAction {
        if (status != GameStatus.STARTED) {
            throw new InvalidGameStatusForAction("Game must be started to peek top card");
        }

        return putDeck.peekTopCard().toString();
    }

    public Player getPlayer(String username) throws PlayerNotInGame {
        throwExceptionIfPlayerNotInGame(username);
        return players.get(username);
    }

    private boolean isDisplayNameTaken(String displayName) {
        return players.values().stream()
            .anyMatch(p -> displayName.equals(p.getGameName()));
    }

    public List<Card> getCardHistory() {
        return cardHistory;
    }

    public boolean isPlayerSpectating(String username) {
        return spectatingPlayers.contains(username);
    }

    public Set<String> getSpectatingPlayers() {
        return spectatingPlayers;
    }

    public GameSummary getGameSummary() {
        return gameSummary;
    }

    public void declareUno(String username) throws WrongInGameAction {
        if (players.get(username).getDeck().getSize() != 1) {
            throw new WrongInGameAction("You can declare UNO only when you have exactly 1 card");
        }
        if (unoDeclared.add(username)) {
            throw new WrongInGameAction("You have already declared UNO");
        }
    }

    public Player stopUno(String callerUsername, String targetDisplayName)
        throws InvalidGameStatusForAction, PlayerNotInGame, WrongInGameAction {
        throwExceptionIfGameHasNotStarted();
        throwExceptionIfPlayerIsSpectating(callerUsername);
        throwExceptionIfPlayerNotInGame(callerUsername);

        String targetUsername = findUsernameByDisplayName(targetDisplayName);
        if (targetUsername == null) {
            throw new PlayerNotInGame("Player \"" + targetDisplayName + "\" is not active in this game");
        }
        if (targetUsername.equals(callerUsername)) {
            throw new WrongInGameAction("You cannot call STOP UNO on yourself");
        }

        Player target = players.get(targetUsername);
        if (target.getDeck().getSize() != 1) {
            throw new WrongInGameAction("Player \"" + targetDisplayName + "\" does not have exactly 1 card");
        }
        if (unoDeclared.contains(targetUsername)) {
            throw new WrongInGameAction("Player \"" + targetDisplayName + "\" has already declared UNO");
        }

        drawCards(targetUsername, TWO_CARDS_COUNT);
        return target;
    }

    public String getPlayersInfo() throws InvalidGameStatusForAction {
        if (status == GameStatus.ENDED) {
            throw new InvalidGameStatusForAction("Game has already ended");
        }

        StringBuilder result = new StringBuilder();
        result.append("Players in game ").append(gameID).append(":");

        for (int i = 0; i < playerTurns.size(); i++) {
            Player player = players.get(playerTurns.get(i));
            int cardsCount = player.getDeck().getSize();
            result.append(System.lineSeparator()).append("- ").append(player.getGameName());

            if (status == GameStatus.STARTED) {
                result.append(": ").append(cardsCount).append(cardsCount == 1 ? " card" : " cards");
                if (unoDeclared.contains(player.getGameName())) {
                    result.append(" [UNO]");
                }
                if (i == currentPlayerIndex) {
                    result.append(" <- turn");
                }
            }
        }

        return result.toString();
    }

    public String getLastLoser() {
        return lastLoser;
    }

    private String findUsernameByDisplayName(String displayName) {
        return players.values().stream()
            .filter(p -> displayName.equals(p.getGameName()))
            .map(Player::getUsername)
            .findFirst()
            .orElse(null);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Game game)) return false;
        return gameID == game.gameID;
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(gameID);
    }
}


package bg.sofia.uni.fmi.mjt.uno.pipeline;

import bg.sofia.uni.fmi.mjt.uno.players.Player;

import java.io.IOException;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Objects;
import java.util.Queue;

public final class Session {

    private static final int BUFFER_SIZE = 1024;
    private static final String MESSAGE_DELIMITER = "\0";

    private final SocketChannel channel;
    private SelectionKey selectionKey;
    private final ByteBuffer readBuffer;
    private final StringBuilder readStringBuilder;

    private final Queue<ByteBuffer> writeQueue;
    private final StringBuilder responseBuilder;
    private boolean collectingResponse;

    private Player player;

    public Session(SocketChannel channel) {
        this.channel = channel;
        this.selectionKey = null;
        this.readBuffer = ByteBuffer.allocate(BUFFER_SIZE);
        this.readStringBuilder = new StringBuilder();

        this.writeQueue = new ArrayDeque<>();
        this.responseBuilder = new StringBuilder();
        this.collectingResponse = false;

        this.player = null;
    }

    public void setPlayer(Player player) {
        this.player = player;
    }

    public String getUsername() {
        return player == null ? null : player.getUsername();
    }

    public Player getPlayer() {
        return player;
    }

    public void setSelectionKey(SelectionKey key) {
        this.selectionKey = key;
    }

    public SelectionKey getSelectionKey() {
        return selectionKey;
    }

    public ByteBuffer readBuffer() {
        return readBuffer;
    }

    public SocketAddress getRemoteAddress() {
        try {
            return channel.getRemoteAddress();
        } catch (IOException e) {
            return null;
        }
    }

    public void appendToInput(String chunk) {
        readStringBuilder.append(chunk);
    }

    public String pollLine(String delim) {
        int idx = readStringBuilder.indexOf(delim);

        if (idx == -1) {
            return null;
        }

        String line = readStringBuilder.substring(0, idx);
        readStringBuilder.delete(0, idx + delim.length());

        return line;
    }

    public synchronized void beginResponse() {
        responseBuilder.setLength(0);
        collectingResponse = true;
    }

    public synchronized void finishResponse() {
        if (!collectingResponse) {
            return;
        }

        enqueueMessage(responseBuilder.toString());

        responseBuilder.setLength(0);
        collectingResponse = false;
    }

    public synchronized void write(String message) throws IOException {
        if (collectingResponse) {
            responseBuilder.append(message);
        } else {
            enqueueMessage(message);
        }
    }

    private void enqueueMessage(String message) {
        if (selectionKey == null || !selectionKey.isValid()) {
            return;
        }

        byte[] bytes = (message + MESSAGE_DELIMITER).getBytes(StandardCharsets.UTF_8);
        writeQueue.add(ByteBuffer.wrap(bytes));

        selectionKey.interestOps(selectionKey.interestOps() | SelectionKey.OP_WRITE);
        selectionKey.selector().wakeup();
    }

    public synchronized void writePending() throws IOException {
        while (!writeQueue.isEmpty()) {
            ByteBuffer buffer = writeQueue.peek();

            channel.write(buffer);

            if (buffer.hasRemaining()) {
                return;
            }

            writeQueue.remove();
        }

        if (selectionKey != null && selectionKey.isValid()) {
            selectionKey.interestOps(
                selectionKey.interestOps() & ~SelectionKey.OP_WRITE
            );
        }
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Session session)) return false;
        return Objects.equals(channel, session.channel) &&
            Objects.equals(selectionKey, session.selectionKey);
    }

    @Override
    public int hashCode() {
        return Objects.hash(channel, selectionKey);
    }
}

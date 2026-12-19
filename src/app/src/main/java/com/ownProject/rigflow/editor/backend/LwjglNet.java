package com.ownProject.rigflow.editor.backend;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.net.ServerSocket;
import com.badlogic.gdx.net.ServerSocketHints;
import com.badlogic.gdx.net.Socket;
import com.badlogic.gdx.net.SocketHints;

public final class LwjglNet implements Net {

    public LwjglNet() {
    }

    @Override
    public void cancelHttpRequest(Net.HttpRequest httpRequest) {
        throw new UnsupportedOperationException("Net.cancelHttpRequest is not supported by the RigFlow backend");
    }

    @Override
    public boolean isHttpRequestPending(Net.HttpRequest httpRequest) {
        throw new UnsupportedOperationException("Net.isHttpRequestPending is not supported by the RigFlow backend");
    }

    @Override
    public Socket newClientSocket(Net.Protocol protocol, String host, int port, SocketHints hints) {
        throw new UnsupportedOperationException("Net.newClientSocket is not supported by the RigFlow backend");
    }

    @Override
    public ServerSocket newServerSocket(Net.Protocol protocol, int port, ServerSocketHints hints) {
        throw new UnsupportedOperationException("Net.newServerSocket is not supported by the RigFlow backend");
    }

    @Override
    public ServerSocket newServerSocket(Net.Protocol protocol, String hostname, int port, ServerSocketHints hints) {
        throw new UnsupportedOperationException("Net.newServerSocket is not supported by the RigFlow backend");
    }

    @Override
    public boolean openURI(String uri) {
        throw new UnsupportedOperationException("Net.openURI is not supported by the RigFlow backend");
    }

    @Override
    public void sendHttpRequest(Net.HttpRequest httpRequest, Net.HttpResponseListener httpResponseListener) {
        throw new UnsupportedOperationException("Net.sendHttpRequest is not supported by the RigFlow backend");
    }
}

package ch.cyberduck.core.ftp;

/*
 * Copyright (c) 2002-2026 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 */

import com.github.dockerjava.api.command.CreateContainerCmd;
import com.github.dockerjava.api.model.Capability;
import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.Ports;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.ImageFromDockerfile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * FTP server implementations running in a container to execute integration tests against. Containers are started
 * on first use and shared for the lifetime of the JVM.
 */
public enum FTPTestServer {
    VSFTPD("/ftp/test", 11, () -> new GenericContainer<>(new ImageFromDockerfile("cyberduck-vsftpd", false)
            .withFileFromClasspath("Dockerfile", "vsftpd/Dockerfile")
            .withFileFromClasspath("vsftpd.conf", "vsftpd/vsftpd.conf")
            .withFileFromClasspath("pam", "vsftpd/pam")
            .withBuildArg("FTP_USER", FTPTestServer.USER)
            .withBuildArg("FTP_PASSWORD", FTPTestServer.PASSWORD)
            .withBuildArg("FTP_HOME", "/ftp/test"))
            // Configuration file must be first as it would otherwise override options on the command line
            .withCommand("sh", "-c", "exec vsftpd /etc/vsftpd/vsftpd.conf -obackground=NO" +
                    " -opasv_min_port=$PASV_MIN_PORT" +
                    " -opasv_max_port=$PASV_MAX_PORT" +
                    " -opasv_address=127.0.0.1")
            .withExposedPorts(FTPTestServer.PORT)
            .withLogConsumer(f -> System.out.print("FTPD " + f.getUtf8String()))
            .waitingFor(Wait.forListeningPort().withStartupTimeout(Duration.ofMinutes(2)))),
    PROFTPD("/home/test", 11, () -> new GenericContainer<>(new ImageFromDockerfile("cyberduck-proftpd-ftp", false)
            .withFileFromPath("Dockerfile", Paths.get("src/test/resources/proftpd/Dockerfile"))
            .withFileFromPath("proftpd.conf", Paths.get("src/test/resources/proftpd/proftpd.conf")))
            .withExposedPorts(FTPTestServer.PORT)
            .waitingFor(Wait.forListeningPort().withStartupTimeout(Duration.ofMinutes(5)))),
    // Wide range as pure-ftpd does not set SO_REUSEADDR on passive sockets and ports closed by the server remain in TIME_WAIT
    PUREFTPD("/home/test", 200, () -> new GenericContainer<>(new ImageFromDockerfile("cyberduck-pure-ftpd", false)
            .withFileFromPath("Dockerfile", Paths.get("src/test/resources/pure-ftpd/Dockerfile")))
            // Required to drop privileges
            .withCreateContainerCmdModifier(cmd -> cmd.getHostConfig().withCapAdd(Capability.SYS_NICE, Capability.DAC_READ_SEARCH))
            .withExposedPorts(FTPTestServer.PORT)
            .waitingFor(Wait.forListeningPort().withStartupTimeout(Duration.ofMinutes(5))));

    public static final String USER = "test";
    public static final String PASSWORD = "test";
    public static final int PORT = 21;

    private final String home;
    private final int passivePorts;
    private final Supplier<GenericContainer<?>> factory;
    private GenericContainer<?> container;

    FTPTestServer(final String home, final int passivePorts, final Supplier<GenericContainer<?>> factory) {
        this.home = home;
        this.passivePorts = passivePorts;
        this.factory = factory;
    }

    /**
     * @return Home directory of user in container
     */
    public String home() {
        return home;
    }

    public synchronized GenericContainer<?> container() throws Exception {
        if(null == container) {
            final GenericContainer<?> created = factory.get();
            // Select other ports when any is taken by another process between lookup and start of container
            created.withStartupAttempts(5).withCreateContainerCmdModifier(this::bindPassivePorts);
            created.start();
            Runtime.getRuntime().addShutdownHook(new Thread(created::stop));
            this.awaitGreeting(created);
            container = created;
        }
        return container;
    }

    /**
     * Passive data connections are made to the port announced by the server and must be mapped one to one. Publish
     * a range of ports currently available on the host and configure the server in the container to use the same.
     */
    private void bindPassivePorts(final CreateContainerCmd cmd) {
        final int min = findAvailablePorts(passivePorts);
        final int max = min + passivePorts - 1;
        final List<ExposedPort> exposed = new ArrayList<>(Arrays.asList(cmd.getExposedPorts()));
        final Ports bindings = cmd.getHostConfig().getPortBindings();
        for(int port = min; port <= max; port++) {
            exposed.add(ExposedPort.tcp(port));
            bindings.bind(ExposedPort.tcp(port), Ports.Binding.bindPort(port));
        }
        cmd.withExposedPorts(exposed);
        cmd.getHostConfig().withPortBindings(bindings);
        final List<String> env = new ArrayList<>(Arrays.asList(cmd.getEnv()));
        env.add(String.format("PASV_MIN_PORT=%d", min));
        env.add(String.format("PASV_MAX_PORT=%d", max));
        cmd.withEnv(env);
    }

    /**
     * @param count Number of consecutive ports
     * @return First port of range below the ports used for outgoing connections on macOS, where Docker Desktop may
     * publish a port already in use without failure
     */
    private static int findAvailablePorts(final int count) {
        for(int attempt = 0; attempt < 100; attempt++) {
            final int min = ThreadLocalRandom.current().nextInt(40000, 49152 - count + 1);
            if(IntStream.range(min, min + count).allMatch(FTPTestServer::isAvailable)) {
                return min;
            }
        }
        throw new IllegalStateException(String.format("No range of %d available ports", count));
    }

    private static boolean isAvailable(final int port) {
        try(ServerSocket socket = new ServerSocket(port)) {
            return true;
        }
        catch(IOException e) {
            return false;
        }
    }

    public String host() throws Exception {
        return this.container().getHost();
    }

    public int port() throws Exception {
        return this.container().getMappedPort(PORT);
    }

    /**
     * Port forwarded to host accepts connections before server is ready to reply
     */
    private void awaitGreeting(final GenericContainer<?> container) throws Exception {
        final long timeout = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while(true) {
            try(Socket socket = new Socket(container.getHost(), container.getMappedPort(PORT))) {
                socket.setSoTimeout(2000);
                final String greeting = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8)).readLine();
                if(null != greeting && greeting.startsWith("220")) {
                    return;
                }
            }
            catch(IOException e) {
                // Retry
            }
            if(System.nanoTime() > timeout) {
                throw new IOException("Timeout waiting for FTP server");
            }
            Thread.sleep(500L);
        }
    }
}

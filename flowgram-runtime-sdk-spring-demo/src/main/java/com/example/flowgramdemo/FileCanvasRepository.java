package com.example.flowgramdemo;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import wang.minggen.flowgram.runtime.bridge.BridgeCanvas;
import wang.minggen.flowgram.runtime.bridge.CanvasQuery;
import wang.minggen.flowgram.runtime.bridge.CanvasRepository;
import wang.minggen.flowgram.runtime.bridge.CanvasVersion;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

@Component
public class FileCanvasRepository implements CanvasRepository {
  private static final String LATEST_FILE = "latest.json";
  private static final String VERSIONS_DIR = "versions";

  private final ObjectMapper objectMapper;
  private final Path root;
  private final AtomicLong loadCount = new AtomicLong();
  private final AtomicLong saveCount = new AtomicLong();

  @Autowired
  public FileCanvasRepository(ObjectMapper objectMapper) {
    this(objectMapper, Paths.get("target", "flowgram-canvas-store"));
  }

  FileCanvasRepository(ObjectMapper objectMapper, Path root) {
    this.objectMapper = objectMapper;
    this.root = root;
  }

  @Override
  public synchronized void save(BridgeCanvas canvas) {
    if (canvas == null || canvas.getBizType() == null || canvas.getBizId() == null) {
      return;
    }
    saveCount.incrementAndGet();
    try {
      Path versionsDir = root.resolve(VERSIONS_DIR);
      Files.createDirectories(versionsDir);

      BridgeCanvas snapshot = copy(canvas);
      List<CanvasVersion> versions = history(canvas.getBizType(), canvas.getBizId());
      long now = System.currentTimeMillis();
      if (snapshot.getCreatedAt() == null) {
        snapshot.setCreatedAt(versions.isEmpty() ? now : versions.get(0).getCanvas().getCreatedAt());
      }
      snapshot.setUpdatedAt(now);
      if (snapshot.getVersion() == null || snapshot.getVersion().length() == 0) {
        snapshot.setVersion(String.valueOf(versions.size() + 1));
      }

      CanvasVersion stored = new CanvasVersion(
          snapshot.getBizType(), snapshot.getBizId(), snapshot.getVersion(), now, copy(snapshot));
      writeJson(latestFile(snapshot.getBizType(), snapshot.getBizId()), snapshot);
      writeJson(versionFile(snapshot.getBizType(), snapshot.getBizId(), snapshot.getVersion()), stored);
    } catch (IOException exception) {
      throw new IllegalStateException("Failed to save flowgram canvas to file store.", exception);
    }
  }

  @Override
  public synchronized BridgeCanvas load(String bizType, String bizId) {
    loadCount.incrementAndGet();
    Path latest = latestFile(bizType, bizId);
    if (!Files.exists(latest)) {
      return null;
    }
    try {
      return readCanvas(latest);
    } catch (IOException exception) {
      throw new IllegalStateException("Failed to load flowgram canvas from file store.", exception);
    }
  }

  @Override
  public synchronized List<BridgeCanvas> list(CanvasQuery query) {
    List<BridgeCanvas> result = new ArrayList<BridgeCanvas>();
    if (!Files.isDirectory(root)) {
      return result;
    }
    try {
      try (DirectoryStream<Path> latestFiles = Files.newDirectoryStream(root, "*" + latestSuffix())) {
        for (Path latest : latestFiles) {
          BridgeCanvas canvas = readCanvas(latest);
          if (matches(canvas, query)) {
            result.add(canvas);
          }
        }
      }
    } catch (IOException exception) {
      throw new IllegalStateException("Failed to list flowgram canvases from file store.", exception);
    }
    Collections.sort(result, new Comparator<BridgeCanvas>() {
      @Override
      public int compare(BridgeCanvas left, BridgeCanvas right) {
        return (left.getBizType() + "/" + left.getBizId()).compareTo(right.getBizType() + "/" + right.getBizId());
      }
    });
    return result;
  }

  @Override
  public synchronized boolean delete(String bizType, String bizId) {
    Path latest = latestFile(bizType, bizId);
    Path versionsDir = root.resolve(VERSIONS_DIR);
    if (!Files.exists(latest)) {
      return false;
    }
    try {
      Files.deleteIfExists(latest);
      if (!Files.isDirectory(versionsDir)) {
        return true;
      }
      List<Path> paths = new ArrayList<Path>();
      try (Stream<Path> stream = Files.walk(versionsDir)) {
        stream.forEach(paths::add);
      }
      Collections.sort(paths, new Comparator<Path>() {
        @Override
        public int compare(Path left, Path right) {
          return right.compareTo(left);
        }
      });
      for (Path path : paths) {
        if (Files.isDirectory(path) || path.getFileName().toString().startsWith(fileStem(bizType, bizId) + "__")) {
          Files.deleteIfExists(path);
        }
      }
      return true;
    } catch (IOException exception) {
      throw new IllegalStateException("Failed to delete flowgram canvas from file store.", exception);
    }
  }

  @Override
  public synchronized List<CanvasVersion> history(String bizType, String bizId) {
    Path versionsDir = root.resolve(VERSIONS_DIR);
    List<CanvasVersion> result = new ArrayList<CanvasVersion>();
    if (!Files.isDirectory(versionsDir)) {
      return result;
    }
    try (DirectoryStream<Path> versionFiles = Files.newDirectoryStream(versionsDir,
        fileStem(bizType, bizId) + "__*.json")) {
      for (Path file : versionFiles) {
        result.add(objectMapper.readValue(file.toFile(), CanvasVersion.class));
      }
    } catch (IOException exception) {
      throw new IllegalStateException("Failed to read flowgram canvas history from file store.", exception);
    }
    Collections.sort(result, new Comparator<CanvasVersion>() {
      @Override
      public int compare(CanvasVersion left, CanvasVersion right) {
        return Long.compare(left.getCreatedAt(), right.getCreatedAt());
      }
    });
    return result;
  }

  @Override
  public synchronized BridgeCanvas loadVersion(String bizType, String bizId, String version) {
    if (version == null || version.length() == 0) {
      return load(bizType, bizId);
    }
    Path versionFile = versionFile(bizType, bizId, version);
    if (!Files.exists(versionFile)) {
      return null;
    }
    try {
      CanvasVersion stored = objectMapper.readValue(versionFile.toFile(), CanvasVersion.class);
      return stored.getCanvas();
    } catch (IOException exception) {
      throw new IllegalStateException("Failed to load flowgram canvas version from file store.", exception);
    }
  }

  public Path getRoot() {
    return root;
  }

  public Path latestFile(String bizType, String bizId) {
    return root.resolve(fileStem(bizType, bizId) + latestSuffix());
  }

  public int canvasCount() {
    return list(null).size();
  }

  public long getLoadCount() {
    return loadCount.get();
  }

  public long getSaveCount() {
    return saveCount.get();
  }

  private Path versionFile(String bizType, String bizId, String version) {
    return root.resolve(VERSIONS_DIR).resolve(fileStem(bizType, bizId) + "__v" + sanitize(version) + ".json");
  }

  private String fileStem(String bizType, String bizId) {
    return sanitize(bizType) + "__" + sanitize(bizId);
  }

  private String latestSuffix() {
    return "__" + LATEST_FILE;
  }

  private String sanitize(String value) {
    String text = value == null || value.length() == 0 ? "_" : value;
    return text.replaceAll("[^A-Za-z0-9._-]", "_");
  }

  private boolean matches(BridgeCanvas canvas, CanvasQuery query) {
    if (query == null) {
      return true;
    }
    return matches(query.getBizType(), canvas.getBizType())
        && matches(query.getBizId(), canvas.getBizId())
        && matches(query.getName(), canvas.getName());
  }

  private boolean matches(String expected, String actual) {
    return expected == null || expected.length() == 0 || expected.equals(actual);
  }

  private BridgeCanvas readCanvas(Path path) throws IOException {
    return objectMapper.readValue(path.toFile(), BridgeCanvas.class);
  }

  private BridgeCanvas copy(BridgeCanvas canvas) {
    return objectMapper.convertValue(canvas, BridgeCanvas.class);
  }

  private void writeJson(Path path, Object value) throws IOException {
    Files.createDirectories(path.getParent());
    Path temp = path.resolveSibling(path.getFileName().toString() + ".tmp");
    objectMapper.writerWithDefaultPrettyPrinter().writeValue(temp.toFile(), value);
    Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
  }
}

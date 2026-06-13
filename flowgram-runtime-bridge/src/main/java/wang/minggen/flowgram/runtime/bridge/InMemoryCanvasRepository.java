package wang.minggen.flowgram.runtime.bridge;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 前后端桥接层的数据访问组件。
 */
public class InMemoryCanvasRepository implements CanvasRepository {
  private final Map<CanvasKey, List<CanvasVersion>> histories =
      new ConcurrentHashMap<CanvasKey, List<CanvasVersion>>();

  @Override
  public void save(BridgeCanvas canvas) {
    if (canvas == null) {
      return;
    }
    CanvasKey key = CanvasKey.of(canvas.getBizType(), canvas.getBizId());
    synchronized (histories) {
      List<CanvasVersion> versions = histories.get(key);
      if (versions == null) {
        versions = new ArrayList<CanvasVersion>();
        histories.put(key, versions);
      }
      BridgeCanvas snapshot = copy(canvas);
      long now = System.currentTimeMillis();
      if (snapshot.getCreatedAt() == null) {
        snapshot.setCreatedAt(versions.isEmpty() ? now : versions.get(0).getCanvas().getCreatedAt());
      }
      snapshot.setUpdatedAt(now);
      if (snapshot.getVersion() == null || snapshot.getVersion().length() == 0) {
        snapshot.setVersion(String.valueOf(versions.size() + 1));
      }
      versions.add(new CanvasVersion(snapshot.getBizType(), snapshot.getBizId(), snapshot.getVersion(), now,
          copy(snapshot)));
    }
  }

  @Override
  public BridgeCanvas load(String bizType, String bizId) {
    synchronized (histories) {
      List<CanvasVersion> versions = histories.get(CanvasKey.of(bizType, bizId));
      if (versions == null || versions.isEmpty()) {
        return null;
      }
      return copy(versions.get(versions.size() - 1).getCanvas());
    }
  }

  @Override
  public List<BridgeCanvas> list(CanvasQuery query) {
    List<BridgeCanvas> result = new ArrayList<BridgeCanvas>();
    synchronized (histories) {
      for (List<CanvasVersion> versions : histories.values()) {
        if (versions == null || versions.isEmpty()) {
          continue;
        }
        BridgeCanvas latest = versions.get(versions.size() - 1).getCanvas();
        if (matches(latest, query)) {
          result.add(copy(latest));
        }
      }
    }
    Collections.sort(result, new Comparator<BridgeCanvas>() {
      @Override
      public int compare(BridgeCanvas left, BridgeCanvas right) {
        String leftKey = left.getBizType() + "/" + left.getBizId();
        String rightKey = right.getBizType() + "/" + right.getBizId();
        return leftKey.compareTo(rightKey);
      }
    });
    return result;
  }

  @Override
  public boolean delete(String bizType, String bizId) {
    synchronized (histories) {
      return histories.remove(CanvasKey.of(bizType, bizId)) != null;
    }
  }

  @Override
  public List<CanvasVersion> history(String bizType, String bizId) {
    synchronized (histories) {
      List<CanvasVersion> versions = histories.get(CanvasKey.of(bizType, bizId));
      if (versions == null) {
        return Collections.emptyList();
      }
      List<CanvasVersion> result = new ArrayList<CanvasVersion>();
      for (CanvasVersion version : versions) {
        result.add(copy(version));
      }
      return result;
    }
  }

  @Override
  public BridgeCanvas loadVersion(String bizType, String bizId, String version) {
    synchronized (histories) {
      List<CanvasVersion> versions = histories.get(CanvasKey.of(bizType, bizId));
      if (versions == null) {
        return null;
      }
      for (CanvasVersion stored : versions) {
        if (version == null || version.equals(stored.getVersion())) {
          return copy(stored.getCanvas());
        }
      }
      return null;
    }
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

  private CanvasVersion copy(CanvasVersion version) {
    return new CanvasVersion(version.getBizType(), version.getBizId(), version.getVersion(),
        version.getCreatedAt(), copy(version.getCanvas()));
  }

  private BridgeCanvas copy(BridgeCanvas source) {
    if (source == null) {
      return null;
    }
    BridgeCanvas copy = new BridgeCanvas();
    copy.setBizType(source.getBizType());
    copy.setBizId(source.getBizId());
    copy.setName(source.getName());
    copy.setVersion(source.getVersion());
    copy.setSchemaVersion(source.getSchemaVersion());
    copy.setEditorVersion(source.getEditorVersion());
    copy.setComponentVersions(source.getComponentVersions() == null
        ? null
        : new LinkedHashMap<String, String>(source.getComponentVersions()));
    copy.setCreatedBy(source.getCreatedBy());
    copy.setUpdatedBy(source.getUpdatedBy());
    copy.setCreatedAt(source.getCreatedAt());
    copy.setUpdatedAt(source.getUpdatedAt());
    copy.setSchema(source.getSchema());
    return copy;
  }
}

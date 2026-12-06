import { useEffect, useState } from "react";
import "./App.css";

const NODES = [
  {
    id: "node1",
    port: 8081,
    url: import.meta.env.VITE_NODE1_URL || "http://localhost:8081"
  },
  {
    id: "node2",
    port: 8082,
    url: import.meta.env.VITE_NODE2_URL || "http://localhost:8082"
  },
  {
    id: "node3",
    port: 8083,
    url: import.meta.env.VITE_NODE3_URL || "http://localhost:8083"
  }
];
function App() {
  const [nodes, setNodes] = useState([]);
  const [selectedNode, setSelectedNode] = useState("node1");
  const [leader, setLeader] = useState("-");
  const [key, setKey] = useState("");
  const [value, setValue] = useState("");
  const [storedData, setStoredData] = useState({});
  const [logs, setLogs] = useState([]);
  const [loading, setLoading] = useState(false);
  const [getResult, setGetResult] = useState("");

  const addLog = (message) => {
    setLogs(previous => [
      { message, time: new Date().toLocaleTimeString() },
      ...previous
    ].slice(0, 20));
  };

 const getSelectedNode = () => {
  return NODES.find(node => node.id === selectedNode);
};

  const fetchCluster = async () => {
    const results = await Promise.all(
      NODES.map(async node => {
        try {
          const response = await fetch(
            `${node.url}/raft/status`
          );
          if (!response.ok) throw new Error("Unavailable");
          const data = await response.json();
          return { ...data, port: node.port, online: true };
        } catch {
          return {
            nodeId: node.id,
            port: node.port,
            role: "OFFLINE",
            online: false
          };
        }
      })
    );

    setNodes(results);

    const currentLeader = results.find(
      node => node.online && node.role === "LEADER"
    );

    setLeader(currentLeader ? currentLeader.nodeId : "No leader");
  };

 const fetchData = async () => {
  try {
    const node = getSelectedNode();
    const response = await fetch(`${node.url}/api/kv`);
    if (!response.ok) throw new Error("Could not fetch data");
    setStoredData(await response.json());
  } catch {
    setStoredData({});
  }
};

  useEffect(() => {
    fetchCluster();
    const timer = setInterval(fetchCluster, 3000);
    return () => clearInterval(timer);
  }, []);

  useEffect(() => {
    fetchData();
  }, [selectedNode]);

  const putValue = async () => {
    if (!key.trim() || !value.trim()) {
      alert("Please enter both key and value");
      return;
    }

    setLoading(true);
    try {
      const node = getSelectedNode();

      const response = await fetch(
        `${node.url}/api/kv/${encodeURIComponent(key)}`,
        {
          method: "PUT",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ value })
        }
      );

      const result = await response.json();

      if (!response.ok) {
        throw new Error(JSON.stringify(result));
      }

      addLog(`PUT ${key} committed successfully`);
      setKey("");
      setValue("");
      setGetResult("");
      await fetchCluster();
      await fetchData();
    } catch (error) {
      addLog(`PUT failed: ${error.message}`);
      alert("Write failed. Check the selected node and leader.");
    }
    setLoading(false);
  };

  const getValue = async () => {
    if (!key.trim()) {
      alert("Please enter a key to retrieve");
      return;
    }

    setLoading(true);
    try {
      const node = getSelectedNode();
      const requestedKey = key.trim();

      const response = await fetch(
        `${node.url}/api/kv/${encodeURIComponent(requestedKey)}`
      );

      const result = await response.json();

      if (!response.ok) {
        throw new Error(result.message || "Key not found");
      }

      setGetResult(`${result.key}: ${result.value}`);
      addLog(`GET ${requestedKey} retrieved successfully`);
    } catch (error) {
      setGetResult("");
      addLog(`GET ${key} failed: ${error.message}`);
      alert(`GET failed: ${error.message}`);
    }
    setLoading(false);
  };

  const deleteValue = async (itemKey) => {
    setLoading(true);
    try {
      const node = getSelectedNode();

      const response = await fetch(
        `${node.url}/api/kv/${encodeURIComponent(itemKey)}`,
        { method: "DELETE" }
      );

      const result = await response.json();

      if (!response.ok) throw new Error(JSON.stringify(result));

      addLog(`DELETE ${itemKey} committed successfully`);
      if (key === itemKey) setGetResult("");
      await fetchData();
      await fetchCluster();
    } catch (error) {
      addLog(`DELETE failed: ${error.message}`);
      alert("Delete failed. Check the selected node and leader.");
    }
    setLoading(false);
  };

  const onlineCount = nodes.filter(node => node.online).length;
  const totalEntries = Object.keys(storedData).length;
const leaderNode = nodes.find(
  node => node.online && node.role === "LEADER"
);

const followerNodes = nodes.filter(
  node => !leaderNode || node.nodeId !== leaderNode.nodeId
);
  return (
    <div className="app">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-icon">R</div>
          <div>
            <h2>Raft<span>Flow</span></h2>
            <p>Distributed KV Store</p>
          </div>
        </div>

        <div className="nav-title">MAIN MENU</div>
        <div className="nav-item active">▦ Dashboard</div>
        <div className="nav-item">◈ Cluster Nodes</div>
        <div className="nav-item">▤ Key Value Store</div>
        <div className="nav-item">◷ Activity Logs</div>

        <div className="sidebar-bottom">
          <div className="connection-dot"></div>
          <div>
            <strong>Local Environment</strong>
            <p>Spring Boot Backend</p>
          </div>
        </div>
      </aside>

      <main className="main">
        <header className="topbar">
          <div>
            <p className="breadcrumb">MONITORING / OVERVIEW</p>
            <h1>Cluster Dashboard</h1>
            <p className="subtitle">Monitor your distributed Raft cluster in real time.</p>
          </div>
          <button className="refresh-btn" onClick={() => {
            fetchCluster();
            fetchData();
          }}>↻ Refresh</button>
        </header>

        <section className="stats-grid">
          <div className="stat-card">
            <p>Total Nodes</p>
            <h2>03</h2>
            <span>Configured cluster nodes</span>
          </div>
          <div className="stat-card">
            <p>Online Nodes</p>
            <h2>{onlineCount}<small> / 3</small></h2>
            <span className="green-text">● Live connections</span>
          </div>
          <div className="stat-card">
            <p>Current Leader</p>
            <h2 className="leader-value">{leader}</h2>
            <span>Active cluster leader</span>
          </div>
          <div className="stat-card">
            <p>Stored Entries</p>
            <h2>{totalEntries}</h2>
            <span>Selected node's data</span>
          </div>
        </section>

        <section className="section">
          <div className="section-heading">
            <div>
              <h2>Cluster Nodes</h2>
              <p>Live status of all three Raft servers</p>
            </div>
            <span className="live-label">● LIVE MONITORING</span>
          </div>

          <div className="nodes-grid">
            {nodes.map(node => (
              <div className={`node-card ${node.role === "LEADER" ? "leader-card" : ""}`} key={node.nodeId}>
                <div className="node-top">
                  <div className="node-icon">▣</div>
                  <span className={`status ${node.online ? node.role.toLowerCase() : "offline"}`}>
                    {node.role}
                  </span>
                </div>
                <h3>{node.nodeId}</h3>
                <p>Port {node.port}</p>
                <div className="node-details">
                  <div><span>Current Term</span><strong>{node.currentTerm ?? "-"}</strong></div>
                  <div><span>Commit Index</span><strong>{node.commitIndex ?? "-"}</strong></div>
                </div>
              </div>
            ))}
          </div>
        </section>
        <section className="section consensus-section">
  <div className="section-heading">
    <div>
      <h2>Raft Consensus Visualization</h2>
      <p>Leader and follower communication overview</p>
    </div>
    <span className="live-label">● CLUSTER TOPOLOGY</span>
  </div>

  <div className="consensus-panel">
    <div className="consensus-leader-area">
      {leaderNode ? (
        <div className="consensus-node leader-node">
          <span className="consensus-icon">♛</span>
          <div>
            <strong>{leaderNode.nodeId}</strong>
            <span>ACTIVE LEADER</span>
          </div>
          <div className="consensus-meta">
            <span>Term: {leaderNode.currentTerm ?? "-"}</span>
            <span>Commit: {leaderNode.commitIndex ?? "-"}</span>
          </div>
        </div>
      ) : (
        <div className="consensus-node offline-node">
          <strong>No active leader</strong>
          <span>Waiting for leader election</span>
        </div>
      )}
    </div>

    <div className="consensus-connector">
      <span>Heartbeat / Log Replication</span>
      <div className="connector-lines">
        <div></div>
        <div></div>
      </div>
    </div>

    <div className="consensus-followers">
      {followerNodes.map(node => (
        <div
          className={`consensus-node ${node.online ? "follower-node" : "offline-node"}`}
          key={node.nodeId}
        >
          <span className="consensus-icon">▣</span>
          <div>
            <strong>{node.nodeId}</strong>
            <span>{node.online ? "FOLLOWER" : "OFFLINE"}</span>
          </div>
          <div className="consensus-meta">
            <span>Term: {node.currentTerm ?? "-"}</span>
            <span>Commit: {node.commitIndex ?? "-"}</span>
          </div>
        </div>
      ))}
      {followerNodes.length === 0 && (
        <p className="empty">Waiting for other nodes...</p>
      )}
    </div>

    <p className="consensus-note">
      The leader coordinates cluster operations. Followers receive heartbeats
      and replicated log entries from the leader.
    </p>
  </div>
</section>

        <section className="content-grid">
          <div className="panel">
            <div className="section-heading">
              <div>
                <h2>Key-Value Operations</h2>
                <p>Write, read, and delete data in the distributed cluster</p>
              </div>
            </div>

            <label>Target Node</label>
            <select value={selectedNode} onChange={e => {
              setSelectedNode(e.target.value);
              setGetResult("");
            }}>
              {NODES.map(node => (
                <option key={node.id} value={node.id}>{node.id} - Port {node.port}</option>
              ))}
            </select>

            <label>Key</label>
            <input value={key} onChange={e => {
              setKey(e.target.value);
              setGetResult("");
            }} placeholder="Enter key..." />

            <label>Value</label>
            <textarea value={value} onChange={e => setValue(e.target.value)} placeholder="Enter value..." rows="3" />

            <button className="primary-btn" onClick={putValue} disabled={loading}>
              {loading ? "Processing..." : "＋ Write Value"}
            </button>

            <button className="small-btn" onClick={getValue} disabled={loading}>
              {loading ? "Processing..." : "↗ Get Value by Key"}
            </button>

            {getResult && (
              <div className="data-row">
                <div>
                  <strong>GET Result</strong>
                  <p>{getResult}</p>
                </div>
              </div>
            )}

            <div className="data-heading">
              <h3>Stored Key-Value Data</h3>
              <button className="small-btn" onClick={fetchData}>Refresh</button>
            </div>

            {Object.entries(storedData).length === 0 ? (
              <p className="empty">No data available on this node.</p>
            ) : (
              Object.entries(storedData).map(([itemKey, itemValue]) => (
                <div className="data-row" key={itemKey}>
                  <div>
                    <strong>{itemKey}</strong>
                    <p>{itemValue}</p>
                  </div>
                  <button className="delete-btn" onClick={() => deleteValue(itemKey)} disabled={loading}>Delete</button>
                </div>
              ))
            )}
          </div>

          <div className="panel">
            <div className="section-heading">
              <div>
                <h2>Activity Logs</h2>
                <p>Dashboard actions and operations</p>
              </div>
            </div>

            {logs.length === 0 ? (
              <p className="empty">No dashboard activity yet.</p>
            ) : (
              <div className="logs">
                {logs.map((log, index) => (
                  <div className="log-row" key={index}>
                    <span className="log-dot"></span>
                    <div>
                      <p>{log.message}</p>
                      <small>{log.time}</small>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </section>

        <footer>RaftFlow · Distributed Consensus Monitoring · Local Development</footer>
      </main>
    </div>
  );
}

export default App;

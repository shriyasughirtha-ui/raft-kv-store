# Mini Distributed Key-Value Store using Raft Consensus

A mini distributed key-value store built using **Java, Spring Boot, and React**. The system uses the Raft consensus algorithm to elect a leader, replicate logs across multiple nodes, and maintain consistent data.

## Project Overview

This project demonstrates how distributed systems coordinate multiple nodes to store data reliably.

The cluster contains three nodes:
- Node 1 – Port 8081
- Node 2 – Port 8082
- Node 3 – Port 8083

One node acts as the **Leader**, while the remaining nodes act as **Followers**. If the leader goes offline, the remaining nodes can elect a new leader.

## Features

- Three-node distributed cluster
- Leader election using Raft
- Heartbeat communication between nodes
- Log replication across nodes
- Majority-based commit mechanism
- Key-value operations (PUT, GET, DELETE)
- Persistent Raft log and state files
- Automatic follower recovery and synchronization
- React dashboard for monitoring cluster status

## Technologies Used

**Backend**
- Java 21
- Spring Boot
- Maven
- REST APIs

**Frontend**
- React
- Vite
- JavaScript
- CSS

**Distributed Systems**
- Raft Consensus Algorithm
- Leader Election
- Heartbeats
- Log Replication
- Commit Index

## Architecture

The application uses a three-node Raft cluster.

```text
             React Dashboard
                    |
                    |
             Spring Boot APIs
                    |
          +---------+---------+
          |         |         |
       Node 1    Node 2    Node 3
       8081      8082      8083
          |         |         |
          +---------+---------+
             Raft Consensus
             Log Replication
```

The leader receives write requests and replicates log entries to followers. An entry is committed after receiving acknowledgements from a majority of the cluster.

## Project Structure

```text
raft-kv-store/
|
|-- raft-kv-store/
|   |-- src/
|   |-- pom.xml
|   |-- mvnw
|   |-- mvnw.cmd
|
|-- raft-dashboard/
|   |-- src/
|   |-- public/
|   |-- package.json
|
|-- .gitignore
|-- README.md
```

## Running the Backend

### 1. Build the backend

Open CMD in the backend folder:

```cmd
cd /d C:\Users\Shriya\Projects\raft-kv-store\raft-kv-store
mvn clean package -DskipTests
```

### 2. Start Node 1

Open a separate CMD window:

```cmd
cd /d C:\Users\Shriya\Projects\raft-kv-store\raft-kv-store
java -Dserver.port=8081 -Draft.node-id=node1 -jar target\raft-kv-store-0.0.1-SNAPSHOT.jar
```

### 3. Start Node 2

Open another CMD window:

```cmd
cd /d C:\Users\Shriya\Projects\raft-kv-store\raft-kv-store
java -Dserver.port=8082 -Draft.node-id=node2 -jar target\raft-kv-store-0.0.1-SNAPSHOT.jar
```

### 4. Start Node 3

Open another CMD window:

```cmd
cd /d C:\Users\Shriya\Projects\raft-kv-store\raft-kv-store
java -Dserver.port=8083 -Draft.node-id=node3 -jar target\raft-kv-store-0.0.1-SNAPSHOT.jar
```

## Running the React Dashboard

Open another CMD window:

```cmd
cd /d C:\Users\Shriya\Projects\raft-kv-store\raft-dashboard
npm install
npm run dev
```

Open the local URL displayed by Vite, usually:

http://localhost:5173

## API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| GET | `/raft/status` | View node status |
| GET | `/raft/log` | View replicated log |
| POST | `/raft/start-election` | Trigger an election |
| GET | `/api/kv/{key}` | Retrieve a value |
| PUT | `/api/kv/{key}` | Store a value |
| DELETE | `/api/kv/{key}` | Delete a value |
| GET | `/actuator/health` | Check node health |

## Example: Store a Key-Value Pair

```cmd
curl -X PUT "http://localhost:8081/api/kv/name" -H "Content-Type: application/json" -d "{\"value\":\"Shriya\"}"
```

Retrieve the value:

```cmd
curl http://localhost:8081/api/kv/name
```

Check node status:

```cmd
curl http://localhost:8081/raft/status
```

## Testing

The project has been tested with:
- Three-node cluster startup
- Leader election
- Leader failure and re-election
- Follower recovery
- Log replication
- Data consistency across all three nodes
- Commit index advancement

## Future Improvements

- Cloud deployment of the backend and frontend
- Automated unit and integration tests
- Improved monitoring and logging
- Better failure recovery demonstrations

## Author

**Shriya Sughirtha Shanmugam**

B.E. Computer Science and Engineering

GitHub: https://github.com/shriyasughirtha-ui

---

*This project was developed as a hands-on exploration of distributed systems and the Raft consensus algorithm.*

## Raft Architecture Diagram

```mermaid
flowchart TB
    A["React Dashboard"] --> B["Spring Boot REST API"]
    B --> C["Raft Cluster"]

    subgraph Cluster["Three-Node Raft Cluster"]
        N1["Node 1<br/>8081"]
        N2["Node 2<br/>8082"]
        N3["Node 3<br/>8083"]

        N1 <-->|"Heartbeats / Log Replication"| N2
        N2 <-->|"Heartbeats / Log Replication"| N3
        N1 <-->|"Heartbeats / Log Replication"| N3
    end

    C --> N1
    C --> N2
    C --> N3

    N1 -.-> D["Leader or Follower"]
    N2 -.-> E["Leader or Follower"]
    N3 -.-> F["Leader or Follower"]

    N1 --> G["Majority-based Commit"]
    N2 --> G
    N3 --> G
```

### How Raft Works

1. **Leader Election:** Nodes vote to elect one leader.
2. **Heartbeat:** The leader periodically sends heartbeats to followers.
3. **Log Replication:** The leader replicates write operations to followers.
4. **Majority Commit:** An entry is committed after acknowledgement from a majority of nodes.
5. **Failover:** If the leader fails, the remaining nodes can elect a new leader.

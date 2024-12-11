#!/bin/bash

# Configuration variables
PLUGIN_DIR="target"
PLUGIN_NAME="loadbalancer"
PLUGIN_NAME_WITH_EXTENSION="loadbalancer.jpi"
JENKINS_IMAGE="jenkins/jenkins:lts"
BASE_DIR="$PWD"
MASTER_HOME="$BASE_DIR/jenkins_home_master"
NODE1_HOME="$BASE_DIR/jenkins_home_node1"
NODE2_HOME="$BASE_DIR/jenkins_home_node2"
JENKINS_UID=1000
JENKINS_GID=1000

# Color formatting
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

# Logging functions
log_info() {
    echo -e ">>> $1"
}

log_success() {
    echo -e "${GREEN}✅ $1${NC}"
}

log_warning() {
    echo -e "${YELLOW}⚠️  $1${NC}"
}

log_error() {
    echo -e "${RED}❌ $1${NC}"
    exit 1
}

# Set correct permissions for a Jenkins home directory
set_jenkins_permissions() {
    local jenkins_home="$1"
    log_info "Setting permissions for: $jenkins_home"
    
    mkdir -p "$jenkins_home"
    sudo chown -R $JENKINS_UID:$JENKINS_GID "$jenkins_home"
    sudo chmod -R 755 "$jenkins_home"
    
    for dir in "plugins" "logs" "tmp" "workspace"; do
        mkdir -p "$jenkins_home/$dir"
        sudo chmod 777 "$jenkins_home/$dir"
    done
}

# Install plugin and restart master
install_plugin_and_restart() {
    log_info "Building plugin"
    mvn clean package || log_error "Plugin build failed"
    
    if [ -f "$PLUGIN_DIR/$PLUGIN_NAME.hpi" ]; then
        if docker-compose ps | grep -q "jenkins-master.*Up"; then
            log_info "Stopping master Jenkins container for plugin update"
            docker-compose stop jenkins-master
        fi

        cp "$PLUGIN_DIR/$PLUGIN_NAME.hpi" "$MASTER_HOME/plugins/$PLUGIN_NAME_WITH_EXTENSION"
        sudo chown $JENKINS_UID:$JENKINS_GID "$MASTER_HOME/plugins/$PLUGIN_NAME_WITH_EXTENSION"
        log_success "Plugin installed to master"

        log_info "Restarting master Jenkins container"
        docker-compose start jenkins-master
        
        log_info "Waiting for Jenkins master to become available"
        local attempts=0
        local max_attempts=12  # Reduced from 30
        
        while [ $attempts -lt $max_attempts ]; do
            if docker-compose logs jenkins-master 2>&1 | grep -q "Jenkins is fully up and running"; then
                log_success "Jenkins master is now available"
                return 0
            fi
            log_info "Still waiting... ($(( max_attempts - attempts )) attempts remaining)"
            attempts=$((attempts + 1))
            sleep 5
        done
        
        # Even if we hit the timeout, check if Jenkins is responding
        if curl -s -f http://localhost:8080 > /dev/null 2>&1; then
            log_success "Jenkins master is responding to requests"
            return 0
        fi
        
        log_warning "Jenkins master availability check timed out, but the service might still be starting"
    else
        log_error "Plugin file not found"
    fi
}


# Node cleanup function
cleanup_node_home() {
    local node_home="$1"
    log_info "Cleaning up node home: $node_home"
    
    rm -f "$node_home/secrets/initialAdminPassword"
    rm -f "$node_home/"*.log
    rm -f "$node_home/.lastStarted"
    rm -f "$node_home/.owner"
    rm -f "$node_home/"*.pid
    rm -rf "$node_home/logs/"
    rm -rf "$node_home/workspace/"*
    find "$node_home" -name "*.lock" -delete
    rm -rf "$node_home/war"
    rm -rf "$node_home/tmp"
    rm -rf "$node_home/plugins/$PLUGIN_NAME_WITH_EXTENSION"
    
    mkdir -p "$node_home/logs"
    mkdir -p "$node_home/plugins"
    mkdir -p "$node_home/tmp"
    
    set_jenkins_permissions "$node_home"
}

# Setup nodes function
setup_nodes() {
    log_info "Setting up node instances"
    
    if [ ! -f "$MASTER_HOME/config.xml" ]; then
        log_warning "Master Jenkins home not found or not configured. Please configure master Jenkins first"
        return 1
    fi
    
    log_info "Cleaning up existing node installations"
    docker-compose stop jenkins-node-1 jenkins-node-2 2>/dev/null || true
    rm -rf "$NODE1_HOME" "$NODE2_HOME"
    
    log_info "Cloning master configuration to nodes"
    for node_home in "$NODE1_HOME" "$NODE2_HOME"; do
        cp -r "$MASTER_HOME/" "$node_home/"
        cleanup_node_home "$node_home"
        rm -f "$node_home/plugins/$PLUGIN_NAME_WITH_EXTENSION"
        log_success "Configuration cloned to $(basename "$node_home")"
    done
}

# Main execution starts here
if ! docker info >/dev/null 2>&1; then
    log_error "Docker is not running. Please start Docker daemon first"
fi

# Set up master home directory
set_jenkins_permissions "$MASTER_HOME"

# Build and install plugin, restart if needed
install_plugin_and_restart

# Setup nodes
setup_nodes

# Create docker-compose configuration
cat > docker-compose.yml << 'EOF'
version: '3.8'
services:
  jenkins-master:
    image: jenkins/jenkins:lts
    container_name: jenkins-master
    ports:
      - "8080:8080"
    volumes:
      - ./jenkins_home_master:/var/jenkins_home
    networks:
      - jenkins-network
    user: "${JENKINS_UID}:${JENKINS_GID}"
    environment:
        JAVA_OPTS: "-Dhudson.security.csrf.GlobalCrumbIssuerConfiguration.DISABLE_CSRF_PROTECTION=false"


  jenkins-node-1:
    image: jenkins/jenkins:lts
    container_name: jenkins-node-1
    ports:
      - "8081:8080"
    volumes:
      - ./jenkins_home_node1:/var/jenkins_home
    networks:
      - jenkins-network
    user: "${JENKINS_UID}:${JENKINS_GID}"
    environment:
        JAVA_OPTS: "-Dhudson.security.csrf.GlobalCrumbIssuerConfiguration.DISABLE_CSRF_PROTECTION=false"


  jenkins-node-2:
    image: jenkins/jenkins:lts
    container_name: jenkins-node-2
    ports:
      - "8082:8080"
    volumes:
      - ./jenkins_home_node2:/var/jenkins_home
    networks:
      - jenkins-network
    user: "${JENKINS_UID}:${JENKINS_GID}"
    environment:
        JAVA_OPTS: "-Dhudson.security.csrf.GlobalCrumbIssuerConfiguration.DISABLE_CSRF_PROTECTION=false"


networks:
  jenkins-network:
    driver: bridge
EOF

log_info "Starting Jenkins instances"
JENKINS_UID=$JENKINS_UID JENKINS_GID=$JENKINS_GID docker-compose up -d

log_success "Jenkins instances started:"
echo "Master Jenkins: http://localhost:8080"
echo "Node 1: http://localhost:8081"
echo "Node 2: http://localhost:8082"

log_info "Streaming Jenkins master logs (Ctrl+C to stop)"
docker-compose logs -f jenkins-master
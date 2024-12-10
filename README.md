# Jenkins Load Balancer Plugin

The Jenkins Load Balancer Plugin enables automatic distribution of build tasks across multiple Jenkins master servers. This plugin helps organizations optimize resource utilization and improve build performance by intelligently routing jobs to the most suitable master server based on current load and availability.

## Features

The plugin provides sophisticated load balancing capabilities through several key features:

Dynamic Load Distribution: Automatically distributes build tasks across configured master servers based on their current load and availability status.

Health Monitoring: Continuously monitors the health and load status of all configured master servers to ensure reliable task distribution.

Transparent Job Execution: Maintains complete visibility of job execution status regardless of which master server handles the build.

Intelligent Routing: Uses smart algorithms to determine the optimal master server for each job based on multiple factors including server load, job requirements, and historical performance.

## Prerequisites

Before installing this plugin, ensure your environment meets these requirements:

- Jenkins LTS 2.440.3 or newer
- Java 17 or newer
- Network connectivity between Jenkins master servers
- Administrative access to all participating Jenkins instances

## Installation

To install the plugin in your Jenkins environment:

1. Download the latest plugin release (.hpi file) from the Jenkins Plugin Repository
2. Navigate to Jenkins > Manage Jenkins > Manage Plugins
3. Select the "Advanced" tab
4. Under "Upload Plugin", choose the downloaded .hpi file
5. Click "Upload"
6. Restart Jenkins when prompted

## Configuration

After installation, configure the plugin through the Jenkins system configuration:

1. Go to Jenkins > Manage Jenkins > Configure System
2. Locate the "Load Balancer Configuration" section
3. Add your master servers by providing:
   - Server URL
   - Authentication credentials
   - Load threshold settings
4. Click "Save" to apply the configuration

## Development

To set up the development environment and build the plugin:

1. Clone the repository:
```bash
git clone https://github.com/your-username/jenkins-load-balancer-plugin.git
cd jenkins-load-balancer-plugin
```

2. Install development dependencies:
```bash
./setup_and_check_environment.sh
```

3. Build the plugin:
```bash
mvn clean package
```

4. Run the plugin in a test Jenkins instance:
```bash
./build_and_run.sh
```

## Project Structure

The plugin follows standard Maven project structure:

```
loadbalancer/
├── src/
│   └── main/
│       ├── java/
│       │   └── io/jenkins/plugins/loadbalancer/
│       │       ├── LoadBalancerPlugin.java
│       │       ├── JenkinsMaster.java
│       │       ├── RemoteExecution.java
│       │       ├── RemoteExecutionTracker.java
│       │       └── LoadBalancerConfiguration.java
│       └── resources/
│           └── io/jenkins/plugins/loadbalancer/
│               └── LoadBalancerConfiguration/
│                   └── config.jelly
├── pom.xml
├── build_and_run.sh
├── build_plugin.sh
└── README.md
```

## Contributing

We welcome contributions to the Jenkins Load Balancer Plugin. To contribute:

1. Fork the repository
2. Create a feature branch
3. Commit your changes
4. Submit a pull request

Please ensure your code follows our coding standards and includes appropriate tests.

## License

This plugin is licensed under the MIT License. See the LICENSE file for details.

## Support

For support, please:
- Check the [Wiki](link-to-wiki) for documentation
- Submit issues through our [Issue Tracker](link-to-issues)
- Join our [Mailing List](link-to-mailing-list) for discussions

## Authors

- Your Name <your.email@example.com>

## Acknowledgments

Special thanks to:
- The Jenkins community
- Contributors to the project
- Organizations using and providing feedback on the plugin

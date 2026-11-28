pipeline {
    agent any
    tools { maven 'Maven 3.9'; jdk 'Java 21' }
    stages {
        stage('Build') { steps { bat 'mvn -B clean package' } }
        stage('Containerize') {
            when { branch 'main' }
            steps { bat 'docker build -t devpath:%BUILD_NUMBER% .' }
        }
    }
    post { always { archiveArtifacts artifacts: 'target/*.jar', fingerprint: true } }
}

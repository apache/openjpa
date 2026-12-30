#!/bin/bash
#
# Licensed to the Apache Software Foundation (ASF) under one
# or more contributor license agreements.  See the NOTICE file
# distributed with this work for additional information
# regarding copyright ownership.  The ASF licenses this file
# to you under the Apache License, Version 2.0 (the
# "License"); you may not use this file except in compliance
# with the License.  You may obtain a copy of the License at
#
# http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing,
# software distributed under the License is distributed on an
# "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
# KIND, either express or implied.  See the License for the
# specific language governing permissions and limitations
# under the License.
#
#set -x
TCK_VERSION="${TCK_VERSION:-3.2.1}"
TCK_BASE="${TCK_VERSION:0:3}"

SCRIPT_ROOT=$(cd -- $(dirname "${0}") && pwd)
PROJECT_ROOT="$(cd "${SCRIPT_ROOT}/../.." && pwd)"

declare -A FULL_DB_LIST=(
    [mysql]=mysql
    [mariadb]=mariadb
    [postgresql]=postgresql
    [mssql]=mssqlserver
    [oracle]=oracle
    [derby]=derby
)

declare -A DOCKER_NAMES=(
    [mysql]=mysql
    [mariadb]=mariadb
    [postgresql]=postgresql
    [mssql]=server
    [oracle]=oracle-free
)

declare -A VERSIONS=(
    [mysql]='8.4.8' #  8.4.8 9.4.0
    [postgresql]='15'
)

#
# Script to download, setup and run the JPA 3.2 TCK against OpenJPA
# using DB selected.
#
# Usage:
#   ./run-tck32.sh [--stop-all] [--no-docker]      # Run full TCK against postgres:15
#       [optional] --stop-all        - will stop all dockerized DB were running
#       [optional] --no-docker       - will NOT start any docker container
#   DB_VERSION=18 ./run-tck32.sh                   # Run full TCK against postgres:18
#   DB_TYPE=mysql ./run-tck32.sh                   # Run full TCK against mysql:8.4.8
#   DB_HOST=myhost:5432 ./run-tck32.sh             # Custom DB host
#   OPENJPA_VERSION=4.2.0-SNAPSHOT ./run-tck32.sh  # Custom OpenJPA version
#
# Prerequisites:
#   - OpenJPA must be built and installed in local Maven repo
#     (run 'mvn install -DskipTests' from the project root)
#   - Java 17+ and Maven 3.9.x (NOTE build will fail with Maven 3.10.0)
#

set -e

# Check required commands
MISSING=""
for cmd in java mvn curl unzip grep sed gpg; do
    if ! command -v "$cmd" &>/dev/null; then
        MISSING="${MISSING}  - ${cmd}\n"
    fi
done
if [[ -n "$MISSING" ]]; then
    echo "ERROR: The following required commands are not available:"
    echo -e "$MISSING"
    echo "Please install them before running this script."
    exit 1
fi

stopAll() {
    for profile in ${!FULL_DB_LIST[@]}; do
        if [[ 'derby' == ${profile} ]]; then
            continue
        fi
        echo "Stopping dockerized ${profile}"
        mvn -N -Ptest-${profile}-docker -f ${PROJECT_ROOT} -Ddocker.stopNamePattern=${DOCKER_NAMES[${profile}]:0:8}* docker:stop -Ddocker.showLogs
    done
}

START_DOCKER=1
declare -a EXTRA_ARGS=()
while [[ $# -gt 0 ]]; do
    case ${1} in
        --stop-all)
            shift
            stopAll
            ;;
        --no-docker)
            shift
            START_DOCKER=""
            ;;
        *)
            echo "GOT extra arg: ${1}"
            EXTRA_ARGS+=("${1}")
            shift
            ;;
    esac
done

TCK_URL="https://download.eclipse.org/jakartaee/persistence/${TCK_BASE}/jakarta-persistence-tck-${TCK_VERSION}.zip"
TCK_SIG_URL="${TCK_URL}.sig"
TCK_DIR="${SCRIPT_ROOT}/target/tck32"
TCK_ZIP="${TCK_DIR}/jakarta-persistence-tck-${TCK_VERSION}.zip"
TCK_SIG="${TCK_ZIP}.sig"
TCK_HOME="${TCK_DIR}/persistence-tck"
OPENJPA_CURRENT=$(mvn org.apache.maven.plugins:maven-help-plugin:evaluate -Dexpression=project.version -f ${PROJECT_ROOT} -q -DforceStdout)
OPENJPA_VERSION="${OPENJPA_VERSION:-${OPENJPA_CURRENT}}"

DB_TYPE="${DB_TYPE:-postgresql}"
DB_HOST="${DB_HOST:-localhost:5555}"
DB_USER="${DB_USER:-tcktest}"
DB_PASSWORD="${DB_PASSWORD:-TcktestPwd13}"
DB_NAME="${DB_NAME:-tcktest}"
DB_URL=""
declare -a JPROPS=()
# system properties of the TCK run itself
declare -a TCK_PROPS=()

DB_HOST_ONLY="${DB_HOST%%:*}"
DB_PORT="${DB_HOST##*:}"

TCK_DB_TYPE="${FULL_DB_LIST[${DB_TYPE}]}"

setProps() {
    local ver="${VERSIONS[${DB_TYPE}]}"
    if [[ -n "${DB_VERSION}" ]]; then
        ver="${DB_VERSION}"
    fi
    if [[ -n "${VERSIONS[${DB_TYPE}]}" ]]; then
        JPROPS+=("-D${DB_TYPE}.server.version=${ver}")
    fi

    case ${DB_TYPE} in
        mysql)
            DB_URL="jdbc:mysql://${DB_HOST}/${DB_NAME}?useSSL=false&allowPublicKeyRetrieval=true&transformedBitIsBoolean=true"
            # MySQL has no sequence objects, so the TCK skips its SEQUENCE tests
            TCK_PROPS+=("-Ddb.supports.sequence=false")
            # The TCK's SQL scripts create upper case tables (PERSON) while entities without @Table map to
            # their entity name (Person): table names must be case insensitive, as on Windows/macOS.
            # With --no-docker the server must be initialised with lower_case_table_names=1 as well.
            JPROPS+=("-Ddocker.mysql.lower_case_table_names=1")
            ;;
        mariadb)
            # the dockerized MariaDB only has the root user
            DB_USER="root"
            DB_URL="jdbc:mariadb://${DB_HOST}/${DB_NAME}?allowPublicKeyRetrieval=true"
            # same as MySQL: the TCK uses the MySQL SQL scripts, so table names must be case insensitive
            JPROPS+=("-Ddocker.mariadb.lower_case_table_names=1")
            # the TCK has no MariaDB profile: use the driver version OpenJPA is tested with
            TCK_PROPS+=("-Dmariadb.jdbc.version=$(mvn org.apache.maven.plugins:maven-help-plugin:evaluate -Dexpression=mariadb.connector.version -f ${PROJECT_ROOT} -q -DforceStdout)")
            ;;
        postgresql)
            DB_URL="jdbc:postgresql://${DB_HOST}/${DB_NAME}"
            ;;
        mssql)
            DB_USER="SA"
            DB_URL="jdbc:sqlserver://${DB_HOST};sendTimeAsDatetime=false;trustServerCertificate=true"
            ;;
        derby)
            START_DOCKER=""
            DB_HOST=localhost:1527
            DB_NAME=derbyDB
            DB_URL="jdbc:derby://${DB_HOST}/${DB_NAME};create=true"
            ;;
        oracle)
            DB_URL="jdbc:oracle:thin:@${DB_HOST}/${DB_NAME}"
            ;;
    esac
    JPROPS+=("-Ddocker.external.${DB_TYPE}.port=${DB_PORT}")
    JPROPS+=("-Dopenjpa.${DB_TYPE}.dbname=${DB_NAME}")
    JPROPS+=("-Dopenjpa.${DB_TYPE}.username=${DB_USER}")
    JPROPS+=("-Dopenjpa.${DB_TYPE}.password=${DB_PASSWORD}")
    JPROPS+=("-Dopenjpa.${DB_TYPE}.url=${DB_URL}")
}

setProps

finalize() {
    if [[ -n "${START_DOCKER}" ]]; then
        echo "Stopping dockerized ${DB_TYPE}"
        mvn -N -f ${PROJECT_ROOT} -Ptest-${DB_TYPE}-docker "${JPROPS[@]}" docker:stop -Ddocker.showLogs
    fi
}
trap finalize EXIT

if [[ -n "${START_DOCKER}" ]]; then
    echo "Starting dockerized ${DB_TYPE}"
    mvn -N -f ${PROJECT_ROOT} -Ptest-${DB_TYPE}-docker "${JPROPS[@]}" docker:start -Ddocker.showLogs
fi

GF_VERSION="${GF_VERSION:-8.0.0}"

echo "=== JPA ${TCK_BASE} TCK Runner for OpenJPA ==="
echo "OpenJPA version: ${OPENJPA_VERSION}"
echo "TCK version:     ${TCK_VERSION}"
echo "GlassFish:       ${GF_VERSION}"
echo "Database:        ${DB_TYPE} (${DB_HOST}/${DB_NAME})"
echo ""

# Step 1: Download TCK if not present
mkdir -p "${TCK_DIR}"
if [[ ! -f "${TCK_ZIP}" ]]; then
    echo "Downloading JPA ${TCK_BASE} TCK..."
    curl -fsL -o "${TCK_ZIP}" "${TCK_URL}"
    curl -fsL -o "${TCK_SIG}" "${TCK_SIG_URL}"
    # keys of the Jakarta EE Specification Committee: the first one signed TCK 3.2.1, the second one TCK 3.2.0
    # https://jakarta.ee/specifications/jakartaee-spec-committee.pub
    for server in hkp://keyserver.ubuntu.com:80 \
                  hkp://ipv4.pool.sks-keyservers.net:80 \
                  hkp://ha.pool.sks-keyservers.net:80 \
                  hkp://pgp.mit.edu:80 \
                  hkp://keyserver.pgp.com:80 \
    ; do
        gpg --keyserver "$server" --recv-keys 9CC7237BA4CACEA8E6AB16743F707642B1F9DAE0 \
            0EBE2237AC8194941AD654C3E1C20D29AAAAC46C && break || echo "Trying new server..."
    done
    gpg --batch --verify "${TCK_SIG}" "${TCK_ZIP}"
    echo "Downloaded."
else
    echo "TCK zip already present, skipping download."
fi

# Step 2: Extract TCK
if [[ ! -d "${TCK_HOME}" ]]; then
    echo "Extracting TCK..."
    cd "${TCK_DIR}" && unzip -q "${TCK_ZIP}"
    echo "Extracted."
else
    echo "TCK already extracted, skipping."
fi

# Step 3: Install TCK artifacts into local Maven repo
echo "Installing TCK artifacts..."
cd "${TCK_HOME}/artifacts" && bash artifact-install.sh "${TCK_VERSION}"
echo "TCK artifacts installed."

# Step 4: Patch TCK pom.xml to add OpenJPA profile (if not already patched)
TCK_POM="${TCK_HOME}/bin/pom.xml"
if [[ -z "$(grep '<id>openjpa</id>' "${TCK_POM}")" ]]; then
    echo "Adding OpenJPA profile to TCK pom.xml..."

    sed '/<\/profiles>/,$d' "${TCK_POM}" > temp
    cat "${SCRIPT_ROOT}/tck32-openjpa-profile.xml" >> temp
    sed '/<\/profiles>/,$!d' "${TCK_POM}" >> temp
    mv temp "${TCK_POM}"

    echo "OpenJPA profile added."
else
    echo "OpenJPA profile already present in TCK pom.xml."
fi

# Step 5: Run TCK
echo ""
echo "=== Running JPA ${TCK_BASE} TCK ==="
echo ""

#    "-Dmysql.jdbc.version=9.7.0" \
mvn -e -f "${TCK_POM}" -P "openjpa,${TCK_DB_TYPE}" verify \
    "-Dopenjpa.version=${OPENJPA_VERSION}" \
    "-Dglassfish.version=${GF_VERSION}" \
    "-Djakarta.persistence.jdbc.user=${DB_USER}" \
    "-Djakarta.persistence.jdbc.password=${DB_PASSWORD}" \
    "-Djakarta.persistence.jdbc.url=${DB_URL}" \
    "${TCK_PROPS[@]}" \
    "${EXTRA_ARGS[@]}"

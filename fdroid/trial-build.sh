#!/bin/bash
# Runs inside registry.gitlab.com/fdroid/fdroidserver:buildserver-trixie, with a shallow fdroiddata checkout as the
# working directory and Prosa's recipe copied into metadata/. A copy of fdroiddata's "fdroid build" CI job
# (.gitlab-ci.yml), reduced to one app and without the publish step. Issue #48.
set -ex
APP="$1"   # appid:versionCode
CI_PROJECT_DIR=$(pwd)

apt-get update
apt-get -y dist-upgrade
test -n "$fdroidserver" || source /etc/profile.d/bsenv.sh
sdkmanager "platform-tools" "build-tools;31.0.0"

# The fdroidserver commit fdroiddata's CI pins (install_fdroid_server).
rm -rf "$fdroidserver"
git clone --shallow-since=2026-07-13 https://gitlab.com/fdroid/fdroidserver.git "$fdroidserver"
git -C "$fdroidserver" checkout -B master a35fdfddd9c66823987a410566a6101186e39c84
export PATH="$fdroidserver:$PATH" PYTHONPATH="$fdroidserver:$fdroidserver/examples" PYTHONUNBUFFERED=true serverwebroot=/tmp
git -C "$home_vagrant/gradlew-fdroid" pull

for d in logs tmp unsigned "$home_vagrant/.android" "$home_vagrant/.gradle" "$home_vagrant/metadata"; do
  test -d "$d" || mkdir "$d"
  chown -R vagrant "$d"
done
ln -s "$CI_PROJECT_DIR/tmp" "$home_vagrant/tmp"
ln -s "$CI_PROJECT_DIR/srclibs" "$home_vagrant/srclibs"
export GRADLE_USER_HOME=$home_vagrant/.gradle
fdroid="sudo --preserve-env --user vagrant env PATH=$fdroidserver:$(sudo --user vagrant -i printenv PATH)
  env PYTHONPATH=$fdroidserver:$fdroidserver/examples env PYTHONUNBUFFERED=true env TERM=$TERM env HOME=$home_vagrant fdroid"

apt-get install -y sudo openjdk-21-jdk-headless
update-alternatives --set java /usr/lib/jvm/java-21-openjdk-amd64/bin/java
appid=${APP%:*}
cp metadata/"$appid".yml "$home_vagrant/metadata/"
chown -R vagrant "$home_vagrant" "$CI_PROJECT_DIR"
cd "$home_vagrant"
ln -s "$CI_PROJECT_DIR" "$home_vagrant/fdroiddata"
$fdroid lint --verbose "$appid" || true
$fdroid fetchsrclibs "$APP" --verbose
# Does F-Droid notice versions from the tags (UpdateCheckMode, UpdateCheckData)? Before the build,
# which removes sudo.
$fdroid checkupdates --verbose --allow-dirty "$appid" || echo "checkupdates failed"
grep -E "^Current" metadata/"$appid".yml
rm "$home_vagrant/fdroiddata"
start=$(date +%s)
status=0
(unset CI; $fdroid build --verbose --test --refresh-scanner --on-server --no-tarball "$APP") || status=$?
echo "fdroid build exit $status after $(( $(date +%s) - start )) s"
exit $status

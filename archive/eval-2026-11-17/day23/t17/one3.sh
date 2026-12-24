o=$W/$4; mkdir $o
$JB/java -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$o -cp $CP:/tmp/claude-1000/s/929635307878/scratchpad/fcls:cls to.etc.rr.plan.Fill $R/$2/$1.dsn $4.cu 0 $o/add.txt > $o/fill.txt 2> $o/fill.err
python3 -I addses.py $R/$3/$1.ses ../score/b/$1.names $o/add.txt $o/$1.ses > $o/add.log 2>&1
for v in before after; do s=$o/$1.ses; [ $v = before ] && s=$R/$3/$1.ses; bash $R/tools/kicad_check.sh $o/$v $s $1 > $o/$v.txt 2>&1; done; date > $o/END
